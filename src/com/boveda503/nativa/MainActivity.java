package com.boveda503.nativa;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.webkit.MimeTypeMap;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class MainActivity extends Activity {
  private LinearLayout listBox;
  private EditText searchBox;
  private TextView statusTxt;
  private int tab = 0;
  private List<File> allFiles = new ArrayList<>();
  private List<File> allApks = new ArrayList<>();

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
      try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()))); }
      catch (Exception e) { startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); }
    }
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Color.parseColor("#080F1E"));
    root.setPadding(24, 36, 24, 24);

    TextView title = new TextView(this);
    title.setText("🗄️ Bóveda 503 · App Nativa Android");
    title.setTextColor(Color.parseColor("#F2B84B"));
    title.setTextSize(19);
    title.setTypeface(null, Typeface.BOLD);
    root.addView(title);

    LinearLayout tabs = new LinearLayout(this);
    tabs.setOrientation(LinearLayout.HORIZONTAL);
    tabs.setPadding(0, 18, 0, 14);
    Button bFiles = makeBtn("📁 Archivos", "#F2B84B", "#080F1E");
    Button bApks  = makeBtn("📲 APKs (Instalar)", "#38BDF8", "#080F1E");
    Button bPerm  = makeBtn("🔓 Permiso", "#34D399", "#080F1E");
    tabs.addView(bFiles, new LinearLayout.LayoutParams(0, -2, 1f));
    tabs.addView(bApks,  new LinearLayout.LayoutParams(0, -2, 1f));
    tabs.addView(bPerm,  new LinearLayout.LayoutParams(-2, -2));
    root.addView(tabs);

    searchBox = new EditText(this);
    searchBox.setHint("Buscar #01, nombre, foto, video, pdf, apk…");
    searchBox.setTextColor(Color.WHITE);
    searchBox.setHintTextColor(Color.parseColor("#8C97B3"));
    searchBox.setBackgroundColor(Color.parseColor("#111B30"));
    searchBox.setPadding(22, 18, 22, 18);
    root.addView(searchBox);

    statusTxt = new TextView(this);
    statusTxt.setTextColor(Color.parseColor("#34D399"));
    statusTxt.setPadding(0, 12, 0, 12);
    root.addView(statusTxt);

    ScrollView scroll = new ScrollView(this);
    listBox = new LinearLayout(this);
    listBox.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(listBox);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

    bFiles.setOnClickListener(v -> { tab = 0; render(); });
    bApks.setOnClickListener(v -> { tab = 1; render(); });
    bPerm.setOnClickListener(v -> {
      if (Build.VERSION.SDK_INT >= 30) startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName())));
    });
    searchBox.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
      public void onTextChanged(CharSequence s, int a, int b, int c) { render(); }
      public void afterTextChanged(Editable s) {}
    });
    setContentView(root);
    scanStorage();
  }

  @Override protected void onResume() { super.onResume(); scanStorage(); }

  private Button makeBtn(String txt, String bg, String fg) {
    Button b = new Button(this);
    b.setText(txt); b.setTextColor(Color.parseColor(fg));
    b.setBackgroundColor(Color.parseColor(bg)); b.setTextSize(12); b.setAllCaps(false);
    return b;
  }

  private void walk(File dir, int depth) {
    if (dir == null || !dir.exists() || depth > 6 || allFiles.size() >= 1500) return;
    String n = dir.getName();
    if (n.startsWith(".") || n.equals("Android") || n.equals("node_modules")) return;
    File[] fs = dir.listFiles();
    if (fs == null) return;
    for (File f : fs) {
      if (f.isDirectory()) walk(f, depth + 1);
      else {
        allFiles.add(f);
        if (f.getName().toLowerCase().endsWith(".apk")) allApks.add(f);
      }
    }
  }

  private void scanStorage() {
    allFiles.clear(); allApks.clear();
    walk(Environment.getExternalStorageDirectory(), 0);
    Collections.sort(allFiles, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
    Collections.sort(allApks, Comparator.comparing(File::getName));
    render();
  }
  private void render() {
    listBox.removeAllViews();
    String q = searchBox.getText().toString().toLowerCase().trim();
    SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
    List<File> src = (tab == 0) ? allFiles : allApks;
    int shown = 0;

    for (int i = 0; i < src.size(); i++) {
      File f = src.get(i);
      String num = String.format(Locale.US, "#%02d", i + 1);
      if (!q.isEmpty() && !num.toLowerCase().contains(q) && !f.getName().toLowerCase().contains(q) && !f.getAbsolutePath().toLowerCase().contains(q)) continue;
      shown++;
      if (shown > 150) break;

      LinearLayout card = new LinearLayout(this);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setBackgroundColor(Color.parseColor("#111B30"));
      card.setPadding(20, 16, 20, 16);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.setMargins(0, 0, 0, 12);
      card.setLayoutParams(lp);

      boolean isApk = f.getName().toLowerCase().endsWith(".apk");
      boolean isInstalled = false;
      String pkgInfo = "";
      if (isApk) {
        PackageManager pm = getPackageManager();
        PackageInfo pi = pm.getPackageArchiveInfo(f.getAbsolutePath(), 0);
        if (pi != null) {
          pkgInfo = " · " + pi.packageName;
          try { pm.getPackageInfo(pi.packageName, 0); isInstalled = true; } catch (Exception ignored) {}
        }
      }

      TextView head = new TextView(this);
      String tag = isApk ? (isInstalled ? " [✅ INSTALADA]" : " [📦 PENDIENTE]") : "";
      head.setText(num + "  " + f.getName() + tag);
      head.setTextColor(isApk ? (isInstalled ? Color.parseColor("#34D399") : Color.parseColor("#F2B84B")) : Color.WHITE);
      head.setTypeface(null, Typeface.BOLD);
      card.addView(head);

      TextView sub = new TextView(this);
      sub.setText(df.format(new Date(f.lastModified())) + " · " + (f.length() / 1024) + " KB" + pkgInfo + "\n" + f.getParent());
      sub.setTextColor(Color.parseColor("#8C97B3"));
      sub.setTextSize(11);
      card.addView(sub);

      LinearLayout actions = new LinearLayout(this);
      actions.setOrientation(LinearLayout.HORIZONTAL);
      actions.setPadding(0, 10, 0, 0);

      if (isApk) {
        Button bInst = makeBtn(isInstalled ? "🔄 Actualizar APK" : "📲 Instalar Ahora", isInstalled ? "#34D399" : "#F2B84B", "#080F1E");
        bInst.setOnClickListener(v -> installApk(f));
        actions.addView(bInst);
      } else {
        Button bOpen = makeBtn("👁️ Abrir", "#38BDF8", "#080F1E");
        bOpen.setOnClickListener(v -> openFile(f));
        actions.addView(bOpen);
        if (f.getName().toLowerCase().endsWith(".zip")) {
          Button bZip = makeBtn("📂 Descomprimir ZIP", "#34D399", "#080F1E");
          bZip.setOnClickListener(v -> unzipFile(f));
          actions.addView(bZip);
        }
      }
      card.addView(actions);
      listBox.addView(card);
    }
    statusTxt.setText((tab == 0 ? "✅ " + shown + " de " + allFiles.size() + " archivos reales del teléfono" : "✅ " + allApks.size() + " APKs detectados en el teléfono"));
  }

  private void installApk(File f) {
    try {
      Uri uri = FileProvider.getUriForFile(this, "com.boveda503.nativa.provider", f);
      Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(i);
    } catch (Exception e) { Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
  }

  private void openFile(File f) {
    try {
      Uri uri = FileProvider.getUriForFile(this, "com.boveda503.nativa.provider", f);
      String ext = MimeTypeMap.getFileExtensionFromUrl(Uri.fromFile(f).toString()).toLowerCase();
      String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
      if (mime == null) mime = "*/*";
      Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(Intent.createChooser(i, "Abrir con"));
    } catch (Exception e) { Toast.makeText(this, "No se pudo abrir: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
  }

  private void unzipFile(File src) {
    try {
      File dst = new File(src.getParentFile(), src.getName().replaceAll("\\.[^.]+$", "") + "_extraido");
      dst.mkdirs();
      try (ZipInputStream zis = new ZipInputStream(new FileInputStream(src))) {
        ZipEntry ze;
        while ((ze = zis.getNextEntry()) != null) {
          File nf = new File(dst, ze.getName());
          if (ze.isDirectory()) nf.mkdirs();
          else {
            nf.getParentFile().mkdirs();
            try (FileOutputStream fos = new FileOutputStream(nf)) {
              byte[] buf = new byte[4096]; int len;
              while ((len = zis.read(buf)) > 0) fos.write(buf, 0, len);
            }
          }
        }
      }
      Toast.makeText(this, "✅ Extraído en: " + dst.getName(), Toast.LENGTH_LONG).show();
      scanStorage();
    } catch (Exception e) { Toast.makeText(this, "Error ZIP: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
  }
}
