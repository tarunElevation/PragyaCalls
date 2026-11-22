package com.contacttransfer.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ContentProviderOperation;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Email;
import android.provider.ContactsContract.CommonDataKinds.Note;
import android.provider.ContactsContract.CommonDataKinds.Organization;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredName;
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal;
import android.provider.ContactsContract.Data;
import android.provider.ContactsContract.RawContacts;
import android.util.SparseBooleanArray;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.LinkedHashSet;

public class MainActivity extends Activity {

    private static final int REQ_PERM = 100;
    private static final int REQ_SAVE = 101;
    private static final int REQ_PICK = 102;

    private static final int BLUE = 0xFF5B4CFF;
    private static final int PINK = 0xFFFF4D8D;
    private static final int BG = 0xFFF4F6FF;
    private static final int INK = 0xFF172B4D;

    private Runnable afterPermission;
    private boolean onPicker = false;
    private ArrayList<Long> ids = new ArrayList<>();
    private ArrayList<String> names = new ArrayList<>();
    private ListView listView;
    private CheckBox selectAll;
    private TextView countTv;
    private Button shareBtn;
    private Button saveBtn;
    private ArrayList<Long> saveSelection;
    private AlertDialog busy;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BLUE);
        showHome();
        if (b == null) handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handleIntent(i);
    }

    @Override
    public void onBackPressed() {
        if (onPicker) showHome();
        else super.onBackPressed();
    }

    private void handleIntent(Intent i) {
        if (i == null) return;
        Uri u = null;
        if (Intent.ACTION_VIEW.equals(i.getAction())) {
            u = i.getData();
        } else if (Intent.ACTION_SEND.equals(i.getAction())) {
            u = (Uri) i.getParcelableExtra(Intent.EXTRA_STREAM);
        }
        if (u == null) return;
        final Uri uri = u;
        setIntent(new Intent());
        new AlertDialog.Builder(this)
                .setTitle("Contacts Import")
                .setMessage("Save this VCF file to your phone contacts?")
                .setPositiveButton("Save", (d, w) -> startImport(uri))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable grad(int a, int b, int radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{a, b});
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable card(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable headerBg(int radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{BLUE, PINK});
        float r = dp(radiusDp);
        g.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
        return g;
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(String label, int c1, int c2, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(grad(c1, c2, 16));
        b.setOnClickListener(l);
        return b;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private void info(String m) {
        if (isFinishing()) return;
        new AlertDialog.Builder(this)
                .setMessage(m)
                .setPositiveButton("OK", null)
                .show();
    }

    private void busyShow(String m) {
        busyHide();
        busy = new AlertDialog.Builder(this)
                .setMessage(m)
                .setCancelable(false)
                .create();
        busy.show();
    }

    private void busyHide() {
        if (busy != null) {
            try {
                busy.dismiss();
            } catch (Exception ignored) {
            }
            busy = null;
        }
    }

    private boolean hasRead() {
        return checkSelfPermission(Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasWrite() {
        return checkSelfPermission(Manifest.permission.WRITE_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void withPermission(Runnable r) {
        if (hasRead() && hasWrite()) {
            r.run();
            return;
        }
        afterPermission = r;
        requestPermissions(new String[]{
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.WRITE_CONTACTS}, REQ_PERM);
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req != REQ_PERM) return;
        Runnable r = afterPermission;
        afterPermission = null;
        if (hasRead() && hasWrite()) {
            if (r != null) r.run();
        } else {
            toast("Contacts permission is required.");
        }
    }

    private int countContacts() {
        try (Cursor c = getContentResolver().query(
                ContactsContract.Contacts.CONTENT_URI,
                new String[]{ContactsContract.Contacts._ID},
                null, null, null)) {
            return c == null ? 0 : c.getCount();
        } catch (Exception e) {
            return -1;
        }
    }

    private void showHome() {
        onPicker = false;
        busyHide();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setPadding(dp(20), dp(36), dp(20), dp(36));
        header.setBackground(headerBg(32));

        TextView logo = text("📇", 48, Color.WHITE, false);
        logo.setGravity(Gravity.CENTER);
        TextView title = text("Contact Transfer", 28, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        TextView sub = text("All Contacts Together • Fast • Easy",
                14, 0xCCFFFFFF, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, 0);
        header.addView(logo);
        header.addView(title);
        header.addView(sub);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(20), dp(20), dp(20));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        String msg = "Select and share all your contacts together";
        if (hasRead()) {
            int n = countContacts();
            if (n >= 0)
                msg = "📱 Your phone has " + n + "  Contacts\n"
                        + "(Including phone and synced Google/Gmail contacts)";
        }
        TextView st = text(msg, 15, INK, false);
        st.setGravity(Gravity.CENTER);
        st.setPadding(dp(16), dp(16), dp(16), dp(16));
        st.setBackground(card(Color.WHITE, 16));
        body.addView(st);

        addBig(body, "✅  Select Contacts & Share", BLUE, PINK,
                v -> openPicker());
        addBig(body, "🚀  Share All Contacts",
                0xFF00B894, 0xFF00CEC9,
                v -> withPermission(() -> shareContacts(null)));
        addBig(body, "💾  Save All Contacts as VCF",
                0xFFFF9F1C, 0xFFFFC048,
                v -> withPermission(() -> saveFile(null)));
        addBig(body, "📥  Import VCF File",
                0xFF6C5CE7, 0xFFA29BFE,
                v -> pickFile());
        addBig(body, "📁  Transfer Photos / Videos / Large Files", 0xFFE17055, 0xFFFAB1A0, v -> startActivity(new Intent(this, FileTransfer.class)));
        addBig(body, "📢  Telegram: The InvinVible", 0xFF0088CC, 0xFF54A9EB, v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/The_InvinVible"))));
        addBig(body, "📢  Telegram: Bleach Hub", 0xFF0088CC, 0xFF54A9EB, v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/bleachhub4"))));

        TextView footer = text("Made with ❤️ by Tarun Chauhan",
                13, 0xFF7B8794, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(24), 0, 0);
        body.addView(footer);

        setContentView(root);
    }

    private void addBig(LinearLayout parent, String label, int c1, int c2,
                        View.OnClickListener l) {
        Button b = button(label, c1, c2, l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60));
        lp.setMargins(0, dp(10), 0, dp(4));
        parent.addView(b, lp);
    }

    private void openPicker() {
        withPermission(() -> {
            showPicker();
            loadContacts();
        });
    }

    private void showPicker() {
        onPicker = true;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(24), dp(20), dp(20));
        header.setBackground(headerBg(24));
        header.addView(text("Select Contacts", 24, Color.WHITE, true));
        countTv = text("Loading…", 14, 0xCCFFFFFF, false);
        countTv.setPadding(0, dp(4), 0, 0);
        header.addView(countTv);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        selectAll = new CheckBox(this);
        selectAll.setText("  Select All (Select All)");
        selectAll.setTextSize(17);
        selectAll.setTextColor(INK);
        selectAll.setTypeface(Typeface.DEFAULT_BOLD);
        selectAll.setPadding(dp(12), dp(12), dp(12), dp(12));
        selectAll.setBackground(card(Color.WHITE, 14));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.setMargins(dp(16), dp(14), dp(16), dp(6));
        root.addView(selectAll, sp);

        listView = new ListView(this);
        listView.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        listView.setBackground(card(Color.WHITE, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.setMargins(dp(16), dp(6), dp(16), dp(6));
        root.addView(listView, lp);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(12), dp(6), dp(12), dp(12));

        shareBtn = button("📤 Share", 0xFF00B894, 0xFF00CEC9,
                v -> shareContacts(selectedIds()));
        saveBtn = button("💾 Save to File", 0xFFFF9F1C, 0xFFFFC048,
                v -> saveFile(selectedIds()));
        LinearLayout.LayoutParams p1 =
                new LinearLayout.LayoutParams(0, dp(56), 1f);
        p1.setMargins(dp(4), 0, dp(4), 0);
        LinearLayout.LayoutParams p2 =
                new LinearLayout.LayoutParams(0, dp(56), 1f);
        p2.setMargins(dp(4), 0, dp(4), 0);
        bar.addView(shareBtn, p1);
        bar.addView(saveBtn, p2);
        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        selectAll.setOnClickListener(v -> {
            boolean on = selectAll.isChecked();
            for (int i = 0; i < names.size(); i++)
                listView.setItemChecked(i, on);
            updateCount();
        });
        listView.setOnItemClickListener((p, v, pos, id) -> updateCount());

        setContentView(root);
    }

    private void loadContacts() {
        new Thread(() -> {
            final ArrayList<Long> li = new ArrayList<>();
            final ArrayList<String> ln = new ArrayList<>();
            try (Cursor c = getContentResolver().query(
                    ContactsContract.Contacts.CONTENT_URI,
                    new String[]{ContactsContract.Contacts._ID,
                            ContactsContract.Contacts.DISPLAY_NAME},
                    null, null,
                    ContactsContract.Contacts.DISPLAY_NAME + " ASC")) {
                while (c != null && c.moveToNext()) {
                    li.add(c.getLong(0));
                    String n = c.getString(1);
                    ln.add(n == null || n.trim().isEmpty() ? "(No name)" : n);
                }
            } catch (Exception e) {
                runOnUiThread(() -> toast("Error: " + e.getMessage()));
            }
            runOnUiThread(() -> {
                if (!onPicker || listView == null) return;
                ids = li;
                names = ln;
                ArrayAdapter<String> ad = new ArrayAdapter<String>(
                        MainActivity.this,
                        android.R.layout.simple_list_item_multiple_choice,
                        ln) {
                    @Override
                    public View getView(int pos, View cv, ViewGroup parent) {
                        View v = super.getView(pos, cv, parent);
                        TextView t = (TextView) v;
                        t.setTextColor(INK);
                        t.setTextSize(17);
                        return v;
                    }
                };
                listView.setAdapter(ad);
                for (int i = 0; i < ln.size(); i++)
                    listView.setItemChecked(i, true);
                updateCount();
            });
        }).start();
    }

    private void updateCount() {
        int c = listView.getCheckedItemCount();
        countTv.setText(c + " / " + names.size() + " Contacts selected");
        shareBtn.setText("📤 Share (" + c + ")");
        selectAll.setChecked(names.size() > 0 && c == names.size());
    }

    private ArrayList<Long> selectedIds() {
        ArrayList<Long> sel = new ArrayList<>();
        SparseBooleanArray a = listView.getCheckedItemPositions();
        for (int i = 0; i < a.size(); i++) {
            int k = a.keyAt(i);
            if (a.valueAt(i) && k < ids.size()) sel.add(ids.get(k));
        }
        return sel;
    }

    private ArrayList<Long> allIds() {
        ArrayList<Long> r = new ArrayList<>();
        try (Cursor c = getContentResolver().query(
                ContactsContract.Contacts.CONTENT_URI,
                new String[]{ContactsContract.Contacts._ID},
                null, null, null)) {
            while (c != null && c.moveToNext()) r.add(c.getLong(0));
        }
        return r;
    }

    private void shareContacts(ArrayList<Long> sel) {
        if (sel != null && sel.isEmpty()) {
            toast("Select at least one contact");
            return;
        }
        busyShow("Preparing contacts…");
        new Thread(() -> {
            try {
                ArrayList<Long> use = sel != null ? sel : allIds();
                File f = new File(getCacheDir(), "MyContacts.vcf");
                final int[] n = new int[1];
                try (OutputStream o = new FileOutputStream(f)) {
                    n[0] = writeVcf(o, use);
                }
                final Uri u = Uri.parse(
                        "content://" + VcfProvider.AUTH + "/MyContacts.vcf");
                runOnUiThread(() -> {
                    busyHide();
                    if (n[0] == 0) {
                        toast("No contacts found");
                        return;
                    }
                    Intent s = new Intent(Intent.ACTION_SEND);
                    s.setType("text/x-vcard");
                    s.putExtra(Intent.EXTRA_STREAM, u);
                    s.setClipData(ClipData.newRawUri("contacts", u));
                    s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    Intent ch = Intent.createChooser(s,
                            n[0] + " Contacts Share (Bluetooth / Quick Share…)");
                    ch.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(ch);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    busyHide();
                    toast("Error: " + e.getMessage());
                });
            }
        }).start();
    }

    private void saveFile(ArrayList<Long> sel) {
        if (sel != null && sel.isEmpty()) {
            toast("Select at least one contact");
            return;
        }
        saveSelection = sel;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/x-vcard");
        i.putExtra(Intent.EXTRA_TITLE, "MyContacts.vcf");
        startActivityForResult(i, REQ_SAVE);
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_PICK);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri u = data.getData();

        if (req == REQ_SAVE) {
            final ArrayList<Long> sel = saveSelection;
            busyShow("Saving file…");
            new Thread(() -> {
                try {
                    ArrayList<Long> use = sel != null ? sel : allIds();
                    final int[] n = new int[1];
                    try (OutputStream o =
                                 getContentResolver().openOutputStream(u)) {
                        n[0] = writeVcf(o, use);
                    }
                    runOnUiThread(() -> {
                        busyHide();
                        info("✅ " + n[0] + " Contacts saved to file.");
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        busyHide();
                        toast("Error: " + e.getMessage());
                    });
                }
            }).start();
        }

        if (req == REQ_PICK) startImport(u);
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .replace("\n", "\\n")
                .replace(";", "\\;")
                .replace(",", "\\,");
    }

    private int writeVcf(OutputStream stream, ArrayList<Long> sel)
            throws IOException {
        BufferedWriter out = new BufferedWriter(
                new OutputStreamWriter(stream, "UTF-8"));
        ContentResolver cr = getContentResolver();
        String[] proj = {Data.MIMETYPE, Data.DISPLAY_NAME, Data.DATA1,
                Data.DATA2, Data.DATA3, Data.DATA4, Data.DATA5, Data.DATA6};
        int n = 0;

        for (Long id : sel) {
            LinkedHashSet<String> lines = new LinkedHashSet<>();
            String fn = null;
            String nLine = null;

            try (Cursor d = cr.query(Data.CONTENT_URI, proj,
                    Data.CONTACT_ID + "=?",
                    new String[]{String.valueOf(id)}, null)) {
                while (d != null && d.moveToNext()) {
                    String mt = d.getString(0);
                    if (fn == null) fn = d.getString(1);
                    if (mt == null) continue;

                    if (StructuredName.CONTENT_ITEM_TYPE.equals(mt)) {
                        if (nLine == null)
                            nLine = "N:" + esc(d.getString(4)) + ";"
                                    + esc(d.getString(3)) + ";"
                                    + esc(d.getString(6)) + ";"
                                    + esc(d.getString(5)) + ";"
                                    + esc(d.getString(7));
                    } else if (Phone.CONTENT_ITEM_TYPE.equals(mt)) {
                        String num = d.getString(2);
                        if (num == null || num.trim().isEmpty()) continue;
                        int t = 0;
                        try {
                            t = Integer.parseInt(d.getString(3));
                        } catch (Exception ignored) {
                        }
                        String tt = t == 1 ? "HOME" : t == 3 ? "WORK"
                                : t == 2 ? "CELL" : "VOICE";
                        lines.add("TEL;TYPE=" + tt + ":" + esc(num.trim()));
                    } else if (Email.CONTENT_ITEM_TYPE.equals(mt)) {
                        String em = d.getString(2);
                        if (em != null && !em.trim().isEmpty())
                            lines.add("EMAIL;TYPE=INTERNET:" + esc(em.trim()));
                    } else if (Organization.CONTENT_ITEM_TYPE.equals(mt)) {
                        String org = d.getString(2);
                        String title = d.getString(5);
                        if (org != null && !org.isEmpty())
                            lines.add("ORG:" + esc(org));
                        if (title != null && !title.isEmpty())
                            lines.add("TITLE:" + esc(title));
                    } else if (StructuredPostal.CONTENT_ITEM_TYPE.equals(mt)) {
                        String ad = d.getString(2);
                        if (ad != null && !ad.isEmpty())
                            lines.add("ADR:;;" + esc(ad) + ";;;;");
                    } else if (Note.CONTENT_ITEM_TYPE.equals(mt)) {
                        String nt = d.getString(2);
                        if (nt != null && !nt.isEmpty())
                            lines.add("NOTE:" + esc(nt));
                    }
                }
            }

            boolean hasName = fn != null && !fn.trim().isEmpty();
            if (!hasName && lines.isEmpty()) continue;
            if (!hasName) fn = "No Name";
            if (nLine == null) nLine = "N:;" + esc(fn) + ";;;";

            out.write("BEGIN:VCARD\r\n");
            out.write("VERSION:3.0\r\n");
            out.write("FN:" + esc(fn) + "\r\n");
            out.write(nLine + "\r\n");
            for (String l : lines) out.write(l + "\r\n");
            out.write("END:VCARD\r\n");
            n++;
        }
        out.flush();
        return n;
    }

    private static class Card {
        String fn = "", family = "", given = "", middle = "",
                prefix = "", suffix = "", org = "", title = "",
                note = "", addr = "";
        ArrayList<String[]> phones = new ArrayList<>();
        ArrayList<String> emails = new ArrayList<>();

        boolean hasN() {
            return !(family.isEmpty() && given.isEmpty() && middle.isEmpty()
                    && prefix.isEmpty() && suffix.isEmpty());
        }
    }

    private String unesc(String s) {
        StringBuilder r = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\\' && i + 1 < s.length()) {
                char nx = s.charAt(++i);
                if (nx == 'n' || nx == 'N') r.append('\n');
                else r.append(nx);
            } else {
                r.append(ch);
            }
        }
        return r.toString();
    }

    private boolean isHex(char c) {
        return (c >= '0' && c <= '9') || (c >= 'A' && c <= 'F')
                || (c >= 'a' && c <= 'f');
    }

    private String decodeQP(String s) {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try {
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (ch == '=' && i + 2 < s.length()
                        && isHex(s.charAt(i + 1)) && isHex(s.charAt(i + 2))) {
                    bo.write(Integer.parseInt(s.substring(i + 1, i + 3), 16));
                    i += 2;
                } else {
                    byte[] b = String.valueOf(ch).getBytes("UTF-8");
                    bo.write(b, 0, b.length);
                }
            }
            return bo.toString("UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    private String[] splitSemi(String v) {
        String[] p = v.split("(?<!\\\\);", -1);
        for (int i = 0; i < p.length; i++) p[i] = unesc(p[i]).trim();
        return p;
    }

    private ArrayList<Card> parseVcf(InputStream in) throws IOException {
        BufferedReader r = new BufferedReader(
                new InputStreamReader(in, "UTF-8"));
        ArrayList<String> logical = new ArrayList<>();
        String line;
        while ((line = r.readLine()) != null) {
            line = line.replace("\uFEFF", "");
            if (!logical.isEmpty()) {
                int last = logical.size() - 1;
                String prev = logical.get(last);
                if (prev.toUpperCase().contains("QUOTED-PRINTABLE")
                        && prev.endsWith("=")) {
                    logical.set(last,
                            prev.substring(0, prev.length() - 1) + line);
                    continue;
                }
                if (line.startsWith(" ") || line.startsWith("\t")) {
                    logical.set(last, prev + line.substring(1));
                    continue;
                }
            }
            logical.add(line);
        }

        ArrayList<Card> cards = new ArrayList<>();
        Card cur = null;
        for (String ln : logical) {
            int colon = ln.indexOf(':');
            if (colon < 0) continue;
            String key = ln.substring(0, colon);
            String val = ln.substring(colon + 1);
            String params = key.toUpperCase();
            String prop = params.split(";")[0].trim();
            int dot = prop.lastIndexOf('.');
            if (dot >= 0) prop = prop.substring(dot + 1);

            if (prop.equals("BEGIN")) {
                cur = new Card();
                continue;
            }
            if (prop.equals("END")) {
                if (cur != null && (!cur.fn.isEmpty() || cur.hasN()
                        || !cur.phones.isEmpty()))
                    cards.add(cur);
                cur = null;
                continue;
            }
            if (cur == null) continue;

            if (params.contains("QUOTED-PRINTABLE")) val = decodeQP(val);

            if (prop.equals("FN")) {
                cur.fn = unesc(val).trim();
            } else if (prop.equals("N")) {
                String[] p = splitSemi(val);
                if (p.length > 0) cur.family = p[0];
                if (p.length > 1) cur.given = p[1];
                if (p.length > 2) cur.middle = p[2];
                if (p.length > 3) cur.prefix = p[3];
                if (p.length > 4) cur.suffix = p[4];
            } else if (prop.equals("TEL")) {
                String num = unesc(val).trim();
                if (num.isEmpty()) continue;
                int t = Phone.TYPE_OTHER;
                if (params.contains("CELL") || params.contains("MOBILE"))
                    t = Phone.TYPE_MOBILE;
                else if (params.contains("WORK")) t = Phone.TYPE_WORK;
                else if (params.contains("HOME")) t = Phone.TYPE_HOME;
                cur.phones.add(new String[]{num, String.valueOf(t)});
            } else if (prop.equals("EMAIL")) {
                String em = unesc(val).trim();
                if (!em.isEmpty()) cur.emails.add(em);
            } else if (prop.equals("ORG")) {
                String[] p = splitSemi(val);
                if (p.length > 0) cur.org = p[0];
            } else if (prop.equals("TITLE")) {
                cur.title = unesc(val).trim();
            } else if (prop.equals("NOTE")) {
                cur.note = unesc(val).trim();
            } else if (prop.equals("ADR")) {
                StringBuilder sb = new StringBuilder();
                for (String p : splitSemi(val)) {
                    if (p.isEmpty()) continue;
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(p);
                }
                cur.addr = sb.toString();
            }
        }
        return cards;
    }

    private void startImport(Uri uri) {
        withPermission(() -> doImport(uri));
    }

    private void doImport(Uri uri) {
        busyShow("Saving contacts…\nPlease wait");
        new Thread(() -> {
            try {
                ArrayList<Card> cards;
                try (InputStream in =
                             getContentResolver().openInputStream(uri)) {
                    cards = parseVcf(in);
                }
                final int[] r = importCards(cards);
                runOnUiThread(() -> {
                    busyHide();
                    showHome();
                    info("✅ " + r[0] + " new contacts saved\n"
                            + "↩️ " + r[1] + " already existed (skipped)"
                            + (r[2] > 0 ? "\n⚠️ " + r[2] + " failed" : ""));
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    busyHide();
                    toast("Import Error: " + e.getMessage());
                });
            }
        }).start();
    }

    private boolean exists(Card c) {
        if (c.phones.isEmpty()) return false;
        try {
            Uri u = Uri.withAppendedPath(
                    ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    Uri.encode(c.phones.get(0)[0]));
            try (Cursor q = getContentResolver().query(u,
                    new String[]{ContactsContract.PhoneLookup._ID},
                    null, null, null)) {
                return q != null && q.moveToFirst();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private int[] importCards(ArrayList<Card> cards) {
        ContentResolver cr = getContentResolver();
        ArrayList<ContentProviderOperation> ops = new ArrayList<>();
        int imported = 0, skipped = 0, failed = 0, inBatch = 0;

        for (Card c : cards) {
            if (exists(c)) {
                skipped++;
                continue;
            }
            int idx = ops.size();
            ops.add(ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
                    .withValue(RawContacts.ACCOUNT_TYPE, null)
                    .withValue(RawContacts.ACCOUNT_NAME, null)
                    .build());

            if (c.hasN() || !c.fn.isEmpty()) {
                ContentProviderOperation.Builder nb =
                        ContentProviderOperation.newInsert(Data.CONTENT_URI)
                                .withValueBackReference(Data.RAW_CONTACT_ID, idx)
                                .withValue(Data.MIMETYPE,
                                        StructuredName.CONTENT_ITEM_TYPE);
                if (c.hasN()) {
                    nb.withValue(StructuredName.GIVEN_NAME, c.given)
                            .withValue(StructuredName.FAMILY_NAME, c.family)
                            .withValue(StructuredName.MIDDLE_NAME, c.middle)
                            .withValue(StructuredName.PREFIX, c.prefix)
                            .withValue(StructuredName.SUFFIX, c.suffix);
                } else {
                    nb.withValue(StructuredName.DISPLAY_NAME, c.fn);
                }
                ops.add(nb.build());
            }
            for (String[] p : c.phones) {
                ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI)
                        .withValueBackReference(Data.RAW_CONTACT_ID, idx)
                        .withValue(Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE)
                        .withValue(Phone.NUMBER, p[0])
                        .withValue(Phone.TYPE, Integer.parseInt(p[1]))
                        .build());
            }
            for (String em : c.emails) {
                ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI)
                        .withValueBackReference(Data.RAW_CONTACT_ID, idx)
                        .withValue(Data.MIMETYPE, Email.CONTENT_ITEM_TYPE)
                        .withValue(Email.ADDRESS, em)
                        .withValue(Email.TYPE, Email.TYPE_OTHER)
                        .build());
            }
            if (!c.org.isEmpty() || !c.title.isEmpty()) {
                ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI)
                        .withValueBackReference(Data.RAW_CONTACT_ID, idx)
                        .withValue(Data.MIMETYPE,
                                Organization.CONTENT_ITEM_TYPE)
                        .withValue(Organization.COMPANY, c.org)
                        .withValue(Organization.TITLE, c.title)
                        .build());
            }
            if (!c.addr.isEmpty()) {
                ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI)
                        .withValueBackReference(Data.RAW_CONTACT_ID, idx)
                        .withValue(Data.MIMETYPE,
                                StructuredPostal.CONTENT_ITEM_TYPE)
                        .withValue(StructuredPostal.FORMATTED_ADDRESS, c.addr)
                        .build());
            }
            if (!c.note.isEmpty()) {
                ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI)
                        .withValueBackReference(Data.RAW_CONTACT_ID, idx)
                        .withValue(Data.MIMETYPE, Note.CONTENT_ITEM_TYPE)
                        .withValue(Note.NOTE, c.note)
                        .build());
            }
            inBatch++;

            if (inBatch >= 40) {
                try {
                    cr.applyBatch(ContactsContract.AUTHORITY, ops);
                    imported += inBatch;
                } catch (Exception e) {
                    failed += inBatch;
                }
                ops.clear();
                inBatch = 0;
            }
        }

        if (inBatch > 0) {
            try {
                cr.applyBatch(ContactsContract.AUTHORITY, ops);
                imported += inBatch;
            } catch (Exception e) {
                failed += inBatch;
            }
        }
        return new int[]{imported, skipped, failed};
    }
}
