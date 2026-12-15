package com.example.notepad;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private static final int REQ_OPEN = 1;
    private static final int REQ_SAVE_AS = 2;

    private EditText editor;
    private TextView title;
    private Uri currentUri = null;
    private String pendingName = "note.txt";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.addView(makeButton("Новый", v -> newFile()));
        bar.addView(makeButton("Открыть", v -> openFile()));
        bar.addView(makeButton("Сохранить", v -> save()));
        bar.addView(makeButton("Как…", v -> askNameAndSaveAs()));
        root.addView(bar);

        title = new TextView(this);
        title.setPadding(24, 8, 24, 8);
        title.setText("Без имени");
        root.addView(title);

        editor = new EditText(this);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setBackground(null);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setHorizontallyScrolling(false);
        editor.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setPadding(24, 8, 24, 8);
        root.addView(editor, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        Intent i = getIntent();
        if (i != null && Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null) {
            loadUri(i.getData());
        }
    }

    private Button makeButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return b;
    }

    private void newFile() {
        editor.setText("");
        currentUri = null;
        title.setText("Без имени");
    }

    private void openFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_OPEN);
    }

    private void save() {
        if (currentUri == null) {
            askNameAndSaveAs();
        } else {
            writeUri(currentUri);
        }
    }

    private void askNameAndSaveAs() {
        final EditText input = new EditText(this);
        input.setText(pendingName);
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Имя файла с расширением (например: a.txt, b.html, c.xyz)")
                .setView(input)
                .setPositiveButton("Далее", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) name = "note.txt";
                    pendingName = name;
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("application/octet-stream");
                    intent.putExtra(Intent.EXTRA_TITLE, name);
                    startActivityForResult(intent, REQ_SAVE_AS);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_OPEN) {
            loadUri(uri);
        } else if (requestCode == REQ_SAVE_AS) {
            writeUri(uri);
        }
    }

    private void loadUri(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            editor.setText(new String(out.toByteArray(), StandardCharsets.UTF_8));
            currentUri = uri;
            title.setText(displayName(uri));
        } catch (Exception e) {
            Toast.makeText(this, "Ошибка открытия: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void writeUri(Uri uri) {
        try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
            out.write(editor.getText().toString().getBytes(StandardCharsets.UTF_8));
            out.flush();
            currentUri = uri;
            title.setText(displayName(uri));
            Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Ошибка сохранения: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Exception ignored) { }
        return uri.getLastPathSegment();
    }
}
