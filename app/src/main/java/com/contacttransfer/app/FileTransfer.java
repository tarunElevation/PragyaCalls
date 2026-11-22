package com.contacttransfer.app;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;

public class FileTransfer extends Activity {
    static final int PORT = 8888;
    static final long GB = 1024L * 1024 * 1024;
    TextView status, tip;
    EditText ipBox;
    ServerSocket server;
    VideoView vv;
    long lastUi = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        build();
    }

    int dp(int v) {
        return (int)(v * getResources().getDisplayMetrics().density);
    }

    Button btn(String t, View.OnClickListener l) {
        Button x = new Button(this);
        x.setText(t);
        x.setTextSize(16);
        x.setOnClickListener(l);
        return x;
    }

    void build() {
        vv = null;
        ScrollView sv = new ScrollView(this);
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(dp(20), dp(24), dp(20), dp(20));
        sv.addView(r);

        TextView h = new TextView(this);
        h.setText("📁 Photo / Video / Large File Transfer");
        h.setTextSize(22);
        h.setTypeface(null, android.graphics.Typeface.BOLD);
        r.addView(h);

        TextView guide = new TextView(this);
        guide.setText("HOW TO CONNECT\\n1. Turn on Hotspot on one phone.\\n2. Connect the second phone to that hotspot.\\n3. On the receiving phone, tap Receive and enter the sender phone's IP.\\n4. On the sending phone, tap Send and select files.\\n\\nBoth phones must be on the same Wi-Fi network. Keep them nearby.");
        guide.setTextSize(15);
        guide.setPadding(0, dp(14), 0, dp(14));
        r.addView(guide);

        r.addView(btn("📶  Open Hotspot / Wi-Fi Settings", v -> openNetworkSettings()));
        r.addView(btn("📤  Send Files", v -> pick()));

        ipBox = new EditText(this);
        ipBox.setSingleLine(true);
        ipBox.setInputType( android.text.InputType.TYPE_CLASS_TEXT );
        ipBox.setHint("Sender phone IP address (e.g. 192.168.43.1)");
        r.addView(ipBox);

        r.addView(btn("📥  Receive Files", v -> {
            String ip = ipBox.getText().toString().trim();
            if (ip.isEmpty()) {
                Toast.makeText(this, "Enter the sender phone IP address", Toast.LENGTH_SHORT).show();
                return;
            }
            receive(ip);
        }));

        r.addView(btn("🎬  Play Video (HD / 4K / 8K)", v -> pickVideo()));

        status = new TextView(this);
        status.setTextSize(16);
        status.setPadding(0, dp(16), 0, dp(8));
        r.addView(status);

        tip = new TextView(this);
        tip.setTextSize(15);
        tip.setTypeface(null, android.graphics.Typeface.BOLD);
        tip.setTextColor(0xFFD63031);
        tip.setVisibility(View.GONE);
        r.addView(tip);

        setContentView(sv);
    }

    void openNetworkSettings() {
        try {
            Intent i = new Intent("android.settings.TETHER_SETTINGS");
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS));
            } catch (Exception x) {
                Toast.makeText(this, "Open Hotspot settings manually", Toast.LENGTH_LONG).show();
            }
        }
    }

    void set(String s) {
        runOnUiThread(() -> {
            if (status != null) status.setText(s);
        });
    }

    void showTip() {
        runOnUiThread(() -> {
            if (tip == null) return;
            tip.setText("LARGE FILE TRANSFER\\nThere is no fixed GB limit in this app. The available storage, Wi-Fi connection and phone stability determine how much you can transfer. 5 GHz Wi-Fi may be faster when both phones support it. Keep both phones nearby and screens on.");
            tip.setVisibility(View.VISIBLE);
        });
    }

    void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, 1);
    }

    void pickVideo() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("video/*");
        startActivityForResult(i, 2);
    }

    @Override protected void onActivityResult(int req, int res, Intent d) {
        super.onActivityResult(req, res, d);
        if (res != RESULT_OK || d == null) return;
        if (req == 1) {
            ArrayList<Uri> list = new ArrayList<>();
            if (d.getClipData() != null) {
                for (int k = 0; k < d.getClipData().getItemCount(); k++)
                    list.add(d.getClipData().getItemAt(k).getUri());
            } else if (d.getData() != null) {
                list.add(d.getData());
            }
            if (!list.isEmpty()) serve(list);
        } else if (req == 2 && d.getData() != null) {
            play(d.getData());
        }
    }

    String nameOf(Uri u) {
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst())
                return c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME));
        } catch (Exception ignored) {}
        return "file_" + System.currentTimeMillis();
    }

    long sizeOf(Uri u) {
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int col = c.getColumnIndex(OpenableColumns.SIZE);
                if (col >= 0 && !c.isNull(col)) return c.getLong(col);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    String myIp() {
        StringBuilder sb = new StringBuilder();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (!a.isLoopbackAddress() && a instanceof Inet4Address)
                        sb.append(a.getHostAddress()).append("\\n");
                }
            }
        } catch (Exception ignored) {}
        return sb.length() == 0 ? "No IP found. Turn on Wi-Fi or Hotspot." : sb.toString().trim();
    }

    void prog(String pre, long done, long total, long t0) {
        long now = System.currentTimeMillis();
        if (now - lastUi < 300) return;
        lastUi = now;
        double mb = done / 1048576.0;
        double sec = Math.max(0.001, (now - t0) / 1000.0);
        set(pre + String.format(Locale.US, "%.0f / %.0f MB  •  %.1f MB/s", mb, total / 1048576.0, mb / sec));
    }

    void serve(ArrayList<Uri> list) {
        long total = 0;
        for (Uri u : list) total += sizeOf(u);
        final long tot = total;
        if (tot >= GB) showTip();

        new Thread(() -> {
            try {
                if (server != null) server.close();
                server = new ServerSocket(PORT);
                set("SENDER IP ADDRESS:\\n" + myIp() + "\\nConnect the other phone to this Wi-Fi / Hotspot, then enter this IP on it.\\n\\nWaiting for receiver...");
                Socket s = server.accept();
                s.setSendBufferSize(1 << 20);
                OutputStream out = s.getOutputStream();
                DataOutputStream dos = new DataOutputStream(out);
                dos.writeInt(list.size());
                byte[] buf = new byte[1 << 20];
                long sent = 0, t0 = System.currentTimeMillis();

                for (Uri u : list) {
                    dos.writeUTF(nameOf(u));
                    long size = sizeOf(u);
                    dos.writeLong(size);
                    dos.flush();
                    try (InputStream in = getContentResolver().openInputStream(u)) {
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            out.write(buf, 0, n);
                            sent += n;
                            prog("Sending: ", sent, tot, t0);
                        }
                    }
                }
                out.flush();
                s.close();
                server.close();
                server = null;
                set("✅ Transfer completed successfully!");
            } catch (Exception e) {
                set("Transfer error: " + e.getMessage());
            }
        }).start();
    }

    OutputStream openOut(String name) throws IOException {
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Downloads.DISPLAY_NAME, name);
            v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ContactTransfer");
            Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (u == null) throw new IOException("Could not create output file");
            OutputStream o = getContentResolver().openOutputStream(u);
            if (o == null) throw new IOException("Could not open output file");
            return o;
        }
        File dir = getExternalFilesDir(null);
        if (dir == null) throw new IOException("Storage unavailable");
        return new FileOutputStream(new File(dir, name));
    }

    void receive(String ip) {
        set("Connecting to sender...");
        new Thread(() -> {
            try {
                Socket s = new Socket();
                s.setReceiveBufferSize(1 << 20);
                s.connect(new InetSocketAddress(ip, PORT), 15000);
                DataInputStream in = new DataInputStream(s.getInputStream());
                int cnt = in.readInt();
                byte[] buf = new byte[1 << 20];
                long got = 0, t0 = System.currentTimeMillis();

                for (int i = 0; i < cnt; i++) {
                    String nm = in.readUTF().replace("/", "_").replace("\\\\", "_");
                    long sz = in.readLong();
                    if (sz >= GB) showTip();
                    try (OutputStream o = openOut(nm)) {
                        long left = sz;
                        while (left > 0) {
                            int n = in.read(buf, 0, (int)Math.min(buf.length, left));
                            if (n < 0) throw new IOException("Connection interrupted");
                            o.write(buf, 0, n);
                            left -= n;
                            got += n;
                            prog("Receiving " + nm + ": ", got, got + left, t0);
                        }
                    }
                }
                s.close();
                set("✅ Done! Files saved in Downloads/ContactTransfer");
            } catch (Exception e) {
                set("Transfer error: " + e.getMessage());
            }
        }).start();
    }

    void play(Uri u) {
        vv = new VideoView(this);
        vv.setMediaController(new MediaController(this));
        vv.setVideoURI(u);
        vv.setOnErrorListener((m, w, e) -> {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u, "video/*");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try {
                startActivity(Intent.createChooser(i, "Open with another player"));
            } catch (Exception ignored) {}
            return true;
        });
        vv.setOnPreparedListener(m -> vv.start());
        setContentView(vv);
    }

    @Override public void onBackPressed() {
        if (vv != null) {
            vv.stopPlayback();
            build();
        } else {
            super.onBackPressed();
        }
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        try {
            if (server != null) server.close();
        } catch (Exception ignored) {}
    }
}
