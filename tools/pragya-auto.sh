#!/data/data/com.termux/files/usr/bin/bash
set -Eeuo pipefail
cd "$(dirname "$0")/.."
MODE="${1:---audit}"
BRANCH="$(git branch --show-current)"
REPORT_DIR="$HOME/.cache/pragyacalls"
mkdir -p "$REPORT_DIR" "$HOME/PragyaCalls-backups"
REPORT="$REPORT_DIR/master-$(date +%Y%m%d-%H%M%S).log"
exec > >(tee "$REPORT") 2>&1

echo "===== PRAGYACALLS MASTER AUTOMATION v2 ====="
echo "Mode: $MODE | Branch: $BRANCH"
echo "Report: $REPORT"

backup() {
  local f
  while IFS= read -r f; do
    [ -f "$f" ] || continue
    cp -p "$f" "$HOME/PragyaCalls-backups/$(basename "$f").$(date +%Y%m%d-%H%M%S).bak"
  done < <(git diff --name-only)
}

validate() {
  echo "===== VALIDATION ====="
  git diff --check
  python - <<'PY'
from pathlib import Path
import sys
s=Path("app/src/main/java/com/pragya/calls/MainActivity.kt").read_text()
checks={
"Five delete actions protected":s.count('Set PragyaCalls as your default phone app to delete call history') == 5,
"Recents receives isDefault":'RecentsTab(log, contacts, isDefault, onCall)' in s,
"Recents signature":'contacts: List<Contact>, isDefault: Boolean' in s,
"Group card receives isDefault":'openKey == en.key, isDefault,' in s,
"Group card signature":'onToggle: () -> Unit, isDefault: Boolean' in s,
}
for name,ok in checks.items():
 print(("PASS" if ok else "FAIL"),name)
if not all(checks.values()):
 sys.exit("Validation failed; no commit or push.")
PY
  echo "===== VALIDATION PASSED ====="
}

case "$MODE" in
  --audit)
    git status --short
    git log -5 --oneline
    gradle --version | head -8
    java -version 2>&1 | head -2
    echo "Audit complete. No files changed."
    ;;
  --ship)
    [ "$BRANCH" != "main" ] || { echo "STOP: Never auto-push directly to main."; exit 1; }
    git remote get-url origin >/dev/null
    backup
    validate
    git add tools/pragya-auto.sh app/src/main/java/com/pragya/calls/MainActivity.kt
    git diff --cached --check
    if ! git diff --cached --quiet; then
      git commit -m "Fix call log permission gating and add master automation"
    else
      echo "No staged changes to commit."
    fi
    git push -u origin "$BRANCH"
    if command -v gh >/dev/null && gh auth status >/dev/null 2>&1; then
      PR="$(gh pr list --head "$BRANCH" --base main --state open --json number --jq '.[0].number' 2>/dev/null || true)"
      if [ -z "$PR" ]; then
        gh pr create --base main --head "$BRANCH" --fill || echo "PR creation needs attention."
      else
        echo "Existing Pull Request: #$PR"
      fi
    else
      echo "GitHub CLI unavailable or not authenticated; branch pushed, PR not created."
    fi
    echo "===== SAFE PUSH COMPLETE; NO RELEASE PUBLISHED ====="
    ;;
  *)
    echo "Usage: bash tools/pragya-auto.sh --audit | --ship"
    exit 2
    ;;
esac
