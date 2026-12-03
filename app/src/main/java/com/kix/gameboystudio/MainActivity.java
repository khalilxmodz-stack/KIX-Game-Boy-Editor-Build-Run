package com.kix.gameboystudio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.provider.OpenableColumns;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final int OPEN_SOURCE = 100;
    private static final int SAVE_SOURCE = 101;
    private static final int OPEN_ROM = 102;
    private static final int SAVE_ROM = 103;

    private LinearLayout root;
    private CodeEditorView editor;
    private TextView fileTitle;
    private TextView statusLine;
    private TextView outputText;
    private Uri currentUri;
    private File currentFile;
    private String currentName = "main.c";
    private boolean highlighting = false;
    private boolean lineNumbers = true;
    private boolean turboTheme = true;
    private String themeId = "turbo";
    private boolean wordWrap = false;
    private int menuBarColor;
    private int toolBarColor;
    private int buttonColor;
    private int buttonBorderColor;
    private int gutterColor;
    private int hintColor;
    private int outputBackgroundColor;
    private int outputTextColor;
    private int statusBackgroundColor;
    private int statusTextColor;
    private int completionBackgroundColor;
    private int completionBarBackgroundColor;
    private HorizontalScrollView completionScroll;
    private LinearLayout completionItems;
    private static final String[] COMPLETION_SYMBOLS = {
            "DISPLAY_ON", "DISPLAY_OFF", "SHOW_BKG", "HIDE_BKG", "SHOW_WIN", "HIDE_WIN",
            "SHOW_SPRITES", "HIDE_SPRITES", "SPRITES_8x8", "SPRITES_8x16",
            "wait_vbl_done", "joypad", "waitpad", "J_A", "J_B", "J_START", "J_SELECT",
            "J_UP", "J_DOWN", "J_LEFT", "J_RIGHT", "set_bkg_data", "set_bkg_tiles",
            "set_win_data", "set_win_tiles", "set_sprite_data", "set_sprite_tile",
            "move_sprite", "move_sprite_abs", "scroll_bkg", "scroll_win",
            "set_palette", "set_bkg_palette", "set_sprite_palette",
            "UINT8", "UINT16", "INT8", "INT16", "BYTE", "UBYTE",
            "void", "char", "int", "unsigned", "const", "static", "struct",
            "if", "else", "for", "while", "switch", "return", "sizeof",
            "printf", "sprintf", "memcpy", "memset", "strlen", "rand",
            "main", "main(void)"
    };
    private float fontSize = 14f;
    private int navy = 0xFF000080;
    private int deepBlue = 0xFF000060;
    private int cyan = 0xFF00FFFF;
    private int white = 0xFFFFFFFF;
    private int yellow = 0xFFFFFF55;
    private int menuText = 0xFF000040;
    private SharedPreferences prefs;
    private GBDKCompiler compiler;
    private File lastBuiltRom;
    private byte[] lastBuiltRomBytes;
    private byte[] pendingRom;
    private boolean buildInProgress = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("kix_editor", MODE_PRIVATE);
        themeId = prefs.getString("theme_id",
                prefs.getBoolean("turbo_theme", true) ? "turbo" : "dark");
        turboTheme = "turbo".equals(themeId);
        lineNumbers = prefs.getBoolean("line_numbers", true);
        wordWrap = prefs.getBoolean("word_wrap", false);
        fontSize = prefs.getFloat("font_size", 14f);
        applyPalette();
        buildInterface();
        initializeCompiler();

        String draft = prefs.getString("draft", null);
        if (draft != null && !draft.isEmpty()) {
            editor.input.setText(draft);
            currentName = prefs.getString("file_name", "main.c");
        } else {
            editor.input.setText(defaultSource());
        }
        updateFileTitle();
        applySyntaxHighlighting();
        updateStatus();
        printOutput("KIX Game Boy Studio 1.3.0\nTurbo C style editor ready.\nTarget: Nintendo Game Boy DMG / GBZ80\nAuto-complete and six themes enabled.\n");
    }

    private void applyPalette() {
        switch (themeId) {
            case "dark":
                navy = 0xFF171A26;
                deepBlue = 0xFF10131D;
                cyan = 0xFF80D8FF;
                white = 0xFFE8ECF5;
                yellow = 0xFFFFD166;
                menuText = 0xFFE8ECF5;
                menuBarColor = 0xFF31415E;
                toolBarColor = 0xFF20283B;
                buttonColor = 0xFF303B55;
                buttonBorderColor = 0xFF6C7895;
                gutterColor = 0xFF10131D;
                hintColor = 0xFF9AA7C8;
                outputBackgroundColor = 0xFF080C12;
                outputTextColor = 0xFFC8E6C9;
                statusBackgroundColor = 0xFF263D50;
                statusTextColor = 0xFFE8ECF5;
                completionBackgroundColor = 0xFF20283B;
                completionBarBackgroundColor = 0xFF10131D;
                break;
            case "light":
                navy = 0xFFF5F7FA;
                deepBlue = 0xFF243B53;
                cyan = 0xFF0B7285;
                white = 0xFF243447;
                yellow = 0xFFFFC857;
                menuText = 0xFFFFFFFF;
                menuBarColor = 0xFF486581;
                toolBarColor = 0xFF334E68;
                buttonColor = 0xFF486581;
                buttonBorderColor = 0xFF829AB1;
                gutterColor = 0xFFE4EAF1;
                hintColor = 0xFF627D98;
                outputBackgroundColor = 0xFFF8FAFC;
                outputTextColor = 0xFF334155;
                statusBackgroundColor = 0xFF486581;
                statusTextColor = 0xFFFFFFFF;
                completionBackgroundColor = 0xFFE4EAF1;
                completionBarBackgroundColor = 0xFFF5F7FA;
                break;
            case "gameboy":
                navy = 0xFFEAF2C7;
                deepBlue = 0xFF31572C;
                cyan = 0xFF4F772D;
                white = 0xFF24351D;
                yellow = 0xFFC5D86D;
                menuText = 0xFFF5F9E6;
                menuBarColor = 0xFF4F772D;
                toolBarColor = 0xFF31572C;
                buttonColor = 0xFF4F772D;
                buttonBorderColor = 0xFF90A955;
                gutterColor = 0xFFDCE7B0;
                hintColor = 0xFF6A7A55;
                outputBackgroundColor = 0xFF172515;
                outputTextColor = 0xFFC6D98F;
                statusBackgroundColor = 0xFF4F772D;
                statusTextColor = 0xFFF5F9E6;
                completionBackgroundColor = 0xFFDCE7B0;
                completionBarBackgroundColor = 0xFFEAF2C7;
                break;
            case "ocean":
                navy = 0xFF102A43;
                deepBlue = 0xFF0B1F33;
                cyan = 0xFF2EC4B6;
                white = 0xFFD9EAF2;
                yellow = 0xFFFFBF69;
                menuText = 0xFFEAF4F4;
                menuBarColor = 0xFF16697A;
                toolBarColor = 0xFF0B3C49;
                buttonColor = 0xFF16697A;
                buttonBorderColor = 0xFF2EC4B6;
                gutterColor = 0xFF0B1F33;
                hintColor = 0xFF7FA6B8;
                outputBackgroundColor = 0xFF071B26;
                outputTextColor = 0xFFB5EAD7;
                statusBackgroundColor = 0xFF16697A;
                statusTextColor = 0xFFEAF4F4;
                completionBackgroundColor = 0xFF0B3C49;
                completionBarBackgroundColor = 0xFF102A43;
                break;
            case "purple":
                navy = 0xFF211B2B;
                deepBlue = 0xFF160F24;
                cyan = 0xFFCDB4DB;
                white = 0xFFF8F0FF;
                yellow = 0xFFFFC6FF;
                menuText = 0xFFF8F0FF;
                menuBarColor = 0xFF5A3E70;
                toolBarColor = 0xFF38264A;
                buttonColor = 0xFF5A3E70;
                buttonBorderColor = 0xFFCDB4DB;
                gutterColor = 0xFF160F24;
                hintColor = 0xFFAA94BD;
                outputBackgroundColor = 0xFF130D1B;
                outputTextColor = 0xFFE2D1F9;
                statusBackgroundColor = 0xFF5A3E70;
                statusTextColor = 0xFFF8F0FF;
                completionBackgroundColor = 0xFF38264A;
                completionBarBackgroundColor = 0xFF211B2B;
                break;
            case "turbo":
            default:
                navy = 0xFF000080;
                deepBlue = 0xFF000060;
                cyan = 0xFF00FFFF;
                white = 0xFFFFFFFF;
                yellow = 0xFFFFFF55;
                menuText = 0xFF000040;
                menuBarColor = 0xFF00AAAA;
                toolBarColor = 0xFF000066;
                buttonColor = 0xFF0000A0;
                buttonBorderColor = 0xFF00BFBF;
                gutterColor = 0xFF000060;
                hintColor = 0xFF9AA7C8;
                outputBackgroundColor = 0xFF050505;
                outputTextColor = 0xFFBFE8BF;
                statusBackgroundColor = 0xFF008080;
                statusTextColor = 0xFFFFFFFF;
                completionBackgroundColor = 0xFF000066;
                completionBarBackgroundColor = 0xFF000080;
                break;
        }
        turboTheme = "turbo".equals(themeId);
    }

    private void buildInterface() {
        Window window = getWindow();
        window.setStatusBarColor(deepBlue);
        window.setNavigationBarColor(deepBlue);
        window.getDecorView().setSystemUiVisibility(0);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(navy);

        LinearLayout titleBar = new LinearLayout(this);
        titleBar.setGravity(Gravity.CENTER_VERTICAL);
        titleBar.setPadding(dp(12), dp(7), dp(10), dp(7));
        titleBar.setBackgroundColor(deepBlue);
        titleBar.addView(text("KIX", 19, cyan, true));
        titleBar.addView(text("  GAME BOY STUDIO", 14, white, true));
        View spacer = new View(this);
        titleBar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        titleBar.addView(text("1.3", 11, yellow, true));
        root.addView(titleBar, new LinearLayout.LayoutParams(-1, dp(44)));

        HorizontalScrollView menusScroll = new HorizontalScrollView(this);
        menusScroll.setHorizontalScrollBarEnabled(false);
        menusScroll.setBackgroundColor(menuBarColor);
        LinearLayout menus = new LinearLayout(this);
        menus.setOrientation(LinearLayout.HORIZONTAL);
        String[] menuNames = {"File", "Edit", "Search", "Run", "Options", "Help"};
        for (String name : menuNames) {
            TextView item = text(" " + name + " ", 13, menuText, true);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(8), dp(8), dp(8), dp(8));
            item.setOnClickListener(v -> showMenu(item, name));
            menus.addView(item, new LinearLayout.LayoutParams(-2, dp(38)));
        }
        menusScroll.addView(menus);
        root.addView(menusScroll);

        HorizontalScrollView toolsScroll = new HorizontalScrollView(this);
        toolsScroll.setHorizontalScrollBarEnabled(false);
        toolsScroll.setBackgroundColor(toolBarColor);
        LinearLayout tools = new LinearLayout(this);
        tools.setPadding(dp(5), dp(5), dp(5), dp(5));
        tools.setGravity(Gravity.CENTER_VERTICAL);
        addTool(tools, "NEW", this::newFile);
        addTool(tools, "OPEN", this::openSourcePicker);
        addTool(tools, "SAVE", this::saveCurrent);
        addTool(tools, "BUILD", this::buildProject);
        addTool(tools, "RUN", this::runEmulator);
        addTool(tools, "API", this::showApiHelp);
        toolsScroll.addView(tools);
        root.addView(toolsScroll);

        LinearLayout editorHeader = new LinearLayout(this);
        editorHeader.setGravity(Gravity.CENTER_VERTICAL);
        editorHeader.setPadding(dp(10), dp(4), dp(10), dp(4));
        editorHeader.setBackgroundColor(deepBlue);
        fileTitle = text("main.c", 12, yellow, true);
        editorHeader.addView(fileTitle);
        View fill = new View(this);
        editorHeader.addView(fill, new LinearLayout.LayoutParams(0, 1, 1));
        editorHeader.addView(text("C  |  GBDK", 11, cyan, true));
        root.addView(editorHeader, new LinearLayout.LayoutParams(-1, dp(30)));

        completionScroll = new HorizontalScrollView(this);
        completionScroll.setHorizontalScrollBarEnabled(false);
        completionScroll.setBackgroundColor(completionBarBackgroundColor);
        completionScroll.setVisibility(View.GONE);
        completionItems = new LinearLayout(this);
        completionItems.setOrientation(LinearLayout.HORIZONTAL);
        completionItems.setGravity(Gravity.CENTER_VERTICAL);
        completionItems.setPadding(dp(5), dp(3), dp(5), dp(3));
        completionScroll.addView(completionItems);
        root.addView(completionScroll, new LinearLayout.LayoutParams(-1, dp(36)));

        editor = new CodeEditorView(this, navy, white, cyan, gutterColor, hintColor);
        editor.setLineNumbersVisible(lineNumbers);
        editor.setFontSize(fontSize);
        editor.input.setHorizontallyScrolling(!wordWrap);
        editor.input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!highlighting) {
                    applySyntaxHighlighting();
                    updateStatus();
                    updateAutoComplete();
                }
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        editor.input.setOnKeyListener((view, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_TAB) {
                int start = Math.max(0, editor.input.getSelectionStart());
                editor.input.getText().insert(start, "    ");
                return true;
            }
            return false;
        });
        editor.input.setOnClickListener(v -> {
            updateStatus();
            updateAutoComplete();
        });
        root.addView(editor, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout outputPanel = new LinearLayout(this);
        outputPanel.setOrientation(LinearLayout.VERTICAL);
        outputPanel.setBackgroundColor(outputBackgroundColor);
        LinearLayout outputHeader = new LinearLayout(this);
        outputHeader.setGravity(Gravity.CENTER_VERTICAL);
        outputHeader.setBackgroundColor(deepBlue);
        TextView outputLabel = text(" MESSAGE / BUILD OUTPUT ", 11, cyan, true);
        outputLabel.setPadding(dp(9), dp(7), dp(9), dp(7));
        outputHeader.addView(outputLabel);
        View outputSpace = new View(this);
        outputHeader.addView(outputSpace, new LinearLayout.LayoutParams(0, 1, 1));
        TextView clear = text("CLEAR", 10, yellow, true);
        clear.setPadding(dp(12), dp(7), dp(12), dp(7));
        outputHeader.addView(clear);
        clear.setOnClickListener(v -> outputText.setText(""));
        outputPanel.addView(outputHeader);
        outputText = text("", 11, outputTextColor, false);
        outputText.setTypeface(Typeface.MONOSPACE);
        outputText.setGravity(Gravity.TOP | Gravity.START);
        outputText.setPadding(dp(9), dp(6), dp(9), dp(6));
        ScrollView outputScroll = new ScrollView(this);
        outputScroll.addView(outputText);
        outputPanel.addView(outputScroll, new LinearLayout.LayoutParams(-1, dp(85)));
        root.addView(outputPanel);

        statusLine = text("Ln 1  Col 1  INS  UTF-8", 10, statusTextColor, true);
        statusLine.setPadding(dp(9), dp(6), dp(9), dp(6));
        statusLine.setBackgroundColor(statusBackgroundColor);
        root.addView(statusLine);

        LinearLayout functionKeys = new LinearLayout(this);
        functionKeys.setBackgroundColor(deepBlue);
        String[] keys = {"F1 Help", "F2 Save", "F3 Open", "F9 Build", "F10 Run"};
        for (String key : keys) {
            TextView k = text(key, 9, cyan, true);
            k.setGravity(Gravity.CENTER);
            k.setPadding(dp(4), dp(8), dp(4), dp(8));
            functionKeys.addView(k, new LinearLayout.LayoutParams(0, -2, 1));
            k.setOnClickListener(v -> {
                if (key.startsWith("F1")) showApiHelp();
                else if (key.startsWith("F2")) saveCurrent();
                else if (key.startsWith("F3")) openSourcePicker();
                else if (key.startsWith("F9")) buildProject();
                else openRomPicker();
            });
        }
        root.addView(functionKeys);
        setContentView(root);
    }

    private void addTool(LinearLayout parent, String label, Runnable action) {
        TextView button = text(label, 11, yellow, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(buttonColor);
        bg.setStroke(dp(1), buttonBorderColor);
        bg.setCornerRadius(dp(3));
        button.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(34));
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(button, lp);
        button.setOnClickListener(v -> action.run());
    }

    private void showMenu(View anchor, String name) {
        PopupMenu popup = new PopupMenu(this, anchor);
        String[] items;
        switch (name) {
            case "File":
                items = new String[]{"New", "Open...", "Save", "Save As...", "New Project...", "Examples"};
                break;
            case "Edit":
                items = new String[]{"Find...", "Go to line...", "Select All", "Autocomplete"};
                break;
            case "Search":
                items = new String[]{"Find...", "Go to line..."};
                break;
            case "Run":
                items = new String[]{"Build", "Run ROM / Inspect...", "Import ROM..."};
                break;
            case "Options":
                items = new String[]{"Font size", "Toggle line numbers", "Toggle word wrap", "Themes..."};
                break;
            default:
                items = new String[]{"GBDK API help", "Keyboard shortcuts", "About KIX Game Boy Studio"};
                break;
        }
        for (String item : items) popup.getMenu().add(item);
        popup.setOnMenuItemClickListener(item -> {
            handleMenuAction(item.getTitle().toString());
            return true;
        });
        popup.show();
    }

    private void handleMenuAction(String action) {
        switch (action) {
            case "New": newFile(); break;
            case "Open...": openSourcePicker(); break;
            case "Save": saveCurrent(); break;
            case "Save As...": saveAsPicker(); break;
            case "New Project...": showNewProjectDialog(); break;
            case "Examples": showExamples(); break;
            case "Find...": showFindDialog(); break;
            case "Go to line...": showGoToDialog(); break;
            case "Select All": editor.input.selectAll(); break;
            case "Autocomplete": showAutocomplete(); break;
            case "Build": buildProject(); break;
            case "Run ROM / Inspect...":
            case "Import ROM...": openRomPicker(); break;
            case "Font size": showFontDialog(); break;
            case "Toggle line numbers":
                lineNumbers = !lineNumbers;
                prefs.edit().putBoolean("line_numbers", lineNumbers).apply();
                editor.setLineNumbersVisible(lineNumbers);
                break;
            case "Toggle word wrap":
                wordWrap = !wordWrap;
                prefs.edit().putBoolean("word_wrap", wordWrap).apply();
                editor.input.setHorizontallyScrolling(!wordWrap);
                break;
            case "Themes...": showThemeDialog(); break;
            case "GBDK API help": showApiHelp(); break;
            case "Keyboard shortcuts": showShortcuts(); break;
            case "About KIX Game Boy Studio": showAbout(); break;
        }
    }

    private void showThemeDialog() {
        String[] labels = {
                "Turbo C Classic", "Modern Dark", "Light Paper",
                "Game Boy Green", "Ocean Blue", "Midnight Purple"
        };
        String[] ids = {"turbo", "dark", "light", "gameboy", "ocean", "purple"};
        int selected = 0;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i].equals(themeId)) selected = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("Choose editor theme")
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    dialog.dismiss();
                    setTheme(ids[which]);
                })
                .setNegativeButton("CLOSE", null)
                .show();
    }

    private void setTheme(String id) {
        themeId = id;
        turboTheme = "turbo".equals(id);
        prefs.edit()
                .putString("theme_id", id)
                .putBoolean("turbo_theme", turboTheme)
                .apply();
        recreate();
    }

    private void newFile() {
        currentUri = null;
        currentName = "untitled.c";
        currentFile = new File(getFilesDir(), "projects/HelloGameBoy/untitled.c");
        editor.input.setText("");
        updateFileTitle();
        printOutput("New C source file created.\n");
        editor.input.requestFocus();
    }

    private void openSourcePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/plain", "text/x-c", "text/x-chdr", "application/octet-stream"});
        startActivityForResult(intent, OPEN_SOURCE);
    }

    private void saveAsPicker() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/x-c");
        intent.putExtra(Intent.EXTRA_TITLE, currentName.endsWith(".c") ? currentName : "main.c");
        startActivityForResult(intent, SAVE_SOURCE);
    }

    private void saveCurrent() {
        String source = editor.input.getText().toString();
        try {
            if (currentUri != null) {
                writeToUri(currentUri, source);
            } else {
                if (currentFile == null) currentFile = new File(getFilesDir(), "projects/HelloGameBoy/main.c");
                File parent = currentFile.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                try (FileOutputStream stream = new FileOutputStream(currentFile)) {
                    stream.write(source.getBytes(StandardCharsets.UTF_8));
                }
            }
            printOutput("Saved: " + currentName + "\n");
            Toast.makeText(this, "Saved " + currentName, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            printOutput("Save failed: " + e.getMessage() + "\n");
            Toast.makeText(this, "Save failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void writeToUri(Uri uri, String source) throws Exception {
        try (OutputStream stream = getContentResolver().openOutputStream(uri, "wt")) {
            if (stream == null) throw new IllegalStateException("Cannot open destination");
            stream.write(source.getBytes(StandardCharsets.UTF_8));
            stream.flush();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == OPEN_SOURCE) {
            try {
                byte[] bytes = readUri(uri);
                currentUri = uri;
                currentFile = null;
                currentName = queryDisplayName(uri);
                editor.input.setText(new String(bytes, StandardCharsets.UTF_8));
                updateFileTitle();
                printOutput("Opened: " + currentName + "\n");
            } catch (Exception e) {
                printOutput("Open failed: " + e.getMessage() + "\n");
            }
        } else if (requestCode == SAVE_SOURCE) {
            try {
                writeToUri(uri, editor.input.getText().toString());
                currentUri = uri;
                currentFile = null;
                currentName = queryDisplayName(uri);
                updateFileTitle();
                printOutput("Saved as: " + currentName + "\n");
            } catch (Exception e) {
                printOutput("Save As failed: " + e.getMessage() + "\n");
            }
        } else if (requestCode == OPEN_ROM) {
            launchEmulator(uri);
        } else if (requestCode == SAVE_ROM) {
            try {
                if (pendingRom == null) throw new IllegalStateException("No built ROM is ready");
                try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                    if (output == null) throw new IllegalStateException("Cannot open export destination");
                    output.write(pendingRom);
                    output.flush();
                }
                printOutput("[EXPORT] ROM saved: " + queryDisplayName(uri) + "\n");
                Toast.makeText(this, "ROM exported", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                printOutput("[EXPORT ERROR] " + e.getMessage() + "\n");
            } finally {
                pendingRom = null;
            }
        }
    }

    private byte[] readUri(Uri uri) throws Exception {
        try (InputStream input = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IllegalStateException("Cannot read file");
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toByteArray();
        }
    }

    private String queryDisplayName(Uri uri) {
        try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) return cursor.getString(index);
            }
        } catch (Exception ignored) { }
        return "source.c";
    }

    private void showNewProjectDialog() {
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint("HelloGameBoy");
        new AlertDialog.Builder(this)
                .setTitle("New Game Boy project")
                .setMessage("A local project folder with main.c, Makefile and README will be created.")
                .setView(name)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create", (dialog, which) -> createProject(name.getText().toString()))
                .show();
    }

    private void createProject(String rawName) {
        String name = rawName.trim().replaceAll("[^A-Za-z0-9_-]", "");
        if (name.isEmpty()) name = "HelloGameBoy";
        File folder = new File(getFilesDir(), "projects/" + name);
        if (!folder.exists() && !folder.mkdirs()) {
            printOutput("Could not create project folder.\n");
            return;
        }
        currentFile = new File(folder, "main.c");
        currentUri = null;
        currentName = "main.c";
        editor.input.setText(defaultSource());
        try {
            writeText(new File(folder, "Makefile"), makefileSource());
            writeText(new File(folder, "README.txt"),
                    "KIX Game Boy Studio project\nTarget: Game Boy DMG\nSDK: GBDK-2020\nBuild: lcc -o main.gb main.c\n");
        } catch (Exception e) {
            printOutput("Project files warning: " + e.getMessage() + "\n");
        }
        updateFileTitle();
        saveCurrent();
        printOutput("Project created: " + folder.getName() + "\n");
    }

    private void showExamples() {
        String[] names = {"Hello World", "Button Input", "Background Tiles"};
        new AlertDialog.Builder(this).setTitle("GBDK examples")
                .setItems(names, (dialog, which) -> {
                    if (which == 0) editor.input.setText(defaultSource());
                    if (which == 1) editor.input.setText(inputExample());
                    if (which == 2) editor.input.setText(tileExample());
                    currentName = names[which].toLowerCase().replace(' ', '_') + ".c";
                    currentUri = null;
                    currentFile = new File(getFilesDir(), "projects/HelloGameBoy/" + currentName);
                    updateFileTitle();
                }).show();
    }

    private void showFindDialog() {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setHint("Text to find");
        new AlertDialog.Builder(this).setTitle("Find in source").setView(field)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Find next", (d, w) -> {
                    String query = field.getText().toString();
                    String content = editor.input.getText().toString();
                    int from = Math.max(0, editor.input.getSelectionEnd());
                    int index = content.indexOf(query, from);
                    if (index < 0 && !query.isEmpty()) index = content.indexOf(query);
                    if (index >= 0) {
                        editor.input.requestFocus();
                        editor.input.setSelection(index, index + query.length());
                    } else Toast.makeText(this, "Text not found", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void showGoToDialog() {
        EditText field = new EditText(this);
        field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        field.setHint("Line number");
        new AlertDialog.Builder(this).setTitle("Go to line").setView(field)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Go", (d, w) -> {
                    try {
                        int line = Math.max(1, Integer.parseInt(field.getText().toString()));
                        int offset = 0;
                        String source = editor.input.getText().toString();
                        for (int i = 1; i < line && offset < source.length(); i++) {
                            int next = source.indexOf('\n', offset);
                            if (next < 0) break;
                            offset = next + 1;
                        }
                        editor.input.requestFocus();
                        editor.input.setSelection(Math.min(offset, source.length()));
                    } catch (Exception ignored) { }
                }).show();
    }

    private boolean isIdentifierCharacter(char value) {
        return value == '_' || Character.isLetterOrDigit(value);
    }

    private void updateAutoComplete() {
        if (editor == null || completionItems == null || completionScroll == null) return;
        String source = editor.input.getText().toString();
        int cursor = editor.input.getSelectionStart();
        if (cursor < 0 || cursor > source.length()) {
            completionScroll.setVisibility(View.GONE);
            return;
        }

        int start = cursor;
        while (start > 0 && isIdentifierCharacter(source.charAt(start - 1))) start--;
        String prefix = source.substring(start, cursor);
        if (prefix.length() == 0) {
            completionScroll.setVisibility(View.GONE);
            return;
        }

        int lineStart = cursor == 0 ? -1 : source.lastIndexOf('\n', cursor - 1);
        String currentLine = source.substring(lineStart + 1, cursor);
        if (currentLine.contains("//") || currentLine.trim().startsWith("*")) {
            completionScroll.setVisibility(View.GONE);
            return;
        }

        java.util.ArrayList<String> matches = new java.util.ArrayList<>();
        for (String item : COMPLETION_SYMBOLS) {
            if (item.regionMatches(true, 0, prefix, 0, prefix.length())
                    && !item.equalsIgnoreCase(prefix) && !matches.contains(item)) {
                matches.add(item);
                if (matches.size() >= 8) break;
            }
        }

        completionItems.removeAllViews();
        if (matches.isEmpty()) {
            completionScroll.setVisibility(View.GONE);
            return;
        }

        TextView label = text("AUTO", 9, cyan, true);
        label.setGravity(Gravity.CENTER);
        label.setPadding(dp(7), dp(5), dp(7), dp(5));
        completionItems.addView(label);
        for (String match : matches) {
            TextView chip = text(match, 10, yellow, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(9), dp(6), dp(9), dp(6));
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(buttonColor);
            shape.setStroke(dp(1), buttonBorderColor);
            shape.setCornerRadius(dp(5));
            chip.setBackground(shape);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(29));
            params.setMargins(dp(3), 0, dp(3), 0);
            completionItems.addView(chip, params);
            chip.setOnClickListener(v -> insertAutoComplete(match));
        }
        completionScroll.setVisibility(View.VISIBLE);
    }

    private void insertAutoComplete(String completion) {
        if (editor == null) return;
        android.text.Editable editable = editor.input.getText();
        int cursor = editor.input.getSelectionStart();
        if (cursor < 0) cursor = editable.length();
        cursor = Math.min(cursor, editable.length());
        int start = cursor;
        while (start > 0 && isIdentifierCharacter(editable.charAt(start - 1))) start--;
        editable.replace(start, cursor, completion);
        int newCursor = start + completion.length();
        editor.input.setSelection(Math.min(newCursor, editable.length()));
        editor.input.requestFocus();
        completionScroll.setVisibility(View.GONE);
        updateStatus();
    }

    private void showAutocomplete() {
        String[] suggestions = {
                "void main(void)", "wait_vbl_done();", "DISPLAY_ON;", "DISPLAY_OFF;",
                "joypad();", "set_bkg_data();", "set_bkg_tiles();", "set_sprite_data();",
                "move_sprite();", "set_sprite_tile();", "SHOW_BKG;", "SHOW_SPRITES;"
        };
        new AlertDialog.Builder(this).setTitle("GBDK quick insert").setItems(suggestions, (d, which) -> {
            int start = Math.max(0, editor.input.getSelectionStart());
            editor.input.getText().insert(start, suggestions[which]);
            editor.input.setSelection(Math.min(start + suggestions[which].length(), editor.input.length()));
        }).show();
    }

    private void showFontDialog() {
        String[] sizes = {"12", "13", "14", "15", "16", "18", "20"};
        new AlertDialog.Builder(this).setTitle("Editor font size").setItems(sizes, (d, which) -> {
            fontSize = Float.parseFloat(sizes[which]);
            prefs.edit().putFloat("font_size", fontSize).apply();
            editor.setFontSize(fontSize);
        }).show();
    }

    private void showApiHelp() {
        new AlertDialog.Builder(this)
                .setTitle("GBDK quick reference")
                .setMessage("Common headers:\n#include <gb/gb.h>\n#include <gb/cgb.h>\n\nDisplay:\nDISPLAY_ON;\nSHOW_BKG;\nSHOW_SPRITES;\nwait_vbl_done();\n\nInput:\njoypad();\nJ_A, J_B, J_START, J_SELECT\n\nGraphics:\nset_bkg_data()\nset_bkg_tiles()\nset_sprite_data()\nset_sprite_tile()\nmove_sprite()\n\nFull API documentation: gbdk.org")
                .setPositiveButton("OK", null).show();
    }

    private void showShortcuts() {
        new AlertDialog.Builder(this).setTitle("Keyboard shortcuts")
                .setMessage("Ctrl + N  New source\nCtrl + O  Open source\nCtrl + S  Save\nCtrl + F  Find\nCtrl + B  Build\nF1  Help\nF2  Save\nF3  Open\nF9  Build\nF10  Run / ROM inspector\nTab  Insert four spaces")
                .setPositiveButton("OK", null).show();
    }

    private void showAbout() {
        new AlertDialog.Builder(this).setTitle("KIX Game Boy Studio")
                .setMessage("Version 1.3.0\nMade by khalilxmodz™\n\nPortrait Android C IDE with a Turbo C-style editor.\n\nFeatures: live C/GBDK autocomplete and six selectable themes.\n\nCompiler: GBDK Emscripten 1.0.2 (legacy GBZ80 target), running as WebAssembly in Android WebView. This is not current GBDK-2020 4.x.\n\nEmulator: Peanut-GB, original DMG mode. Audio and Game Boy Color are not included in this build.")
                .setPositiveButton("OK", null).show();
    }

    private void initializeCompiler() {
        compiler = new GBDKCompiler(this, root, new GBDKCompiler.Listener() {
            @Override
            public void onReady(String version) {
                printOutput("[COMPILER] Ready: " + version + "\n");
                printOutput("[COMPILER] Legacy GBZ80 target; C-to-ROM pipeline is available.\n");
            }

            @Override
            public void onLog(String line) {
                printOutput(line + "\n");
            }

            @Override
            public void onSuccess(byte[] rom, String compilerVersion) {
                buildInProgress = false;
                handleBuildSuccess(rom, compilerVersion);
            }

            @Override
            public void onFailure(String message) {
                buildInProgress = false;
                printOutput("[BUILD ERROR] " + message + "\n");
                Toast.makeText(MainActivity.this, "Build failed: " + message, Toast.LENGTH_LONG).show();
            }
        });
        printOutput("[COMPILER] Loading GBDK WebAssembly modules...\n");
    }

    private void buildProject() {
        saveCurrent();
        if (buildInProgress) {
            Toast.makeText(this, "Build already running", Toast.LENGTH_SHORT).show();
            return;
        }
        if (compiler == null || !compiler.isReady()) {
            printOutput("[BUILD] GBDK WebAssembly modules are not ready yet.\n");
            Toast.makeText(this, "Compiler is still loading", Toast.LENGTH_SHORT).show();
            return;
        }
        buildInProgress = true;
        printOutput("\n[BUILD] Compiling " + currentName + " for Nintendo Game Boy...\n");
        compiler.compile(editor.input.getText().toString());
    }

    private void handleBuildSuccess(byte[] rom, String compilerVersion) {
        if (rom == null || rom.length < 0x150) {
            printOutput("[BUILD ERROR] The compiler returned an invalid ROM.\n");
            return;
        }
        try {
            lastBuiltRomBytes = rom.clone();
            File folder;
            if (currentFile != null) {
                folder = currentFile.getParentFile();
            } else {
                folder = new File(getFilesDir(), "projects/Imported");
            }
            if (folder == null) folder = new File(getFilesDir(), "projects/HelloGameBoy");
            if (!folder.exists() && !folder.mkdirs()) {
                throw new IllegalStateException("Cannot create ROM output folder");
            }
            lastBuiltRom = new File(folder, "main.gb");
            try (FileOutputStream output = new FileOutputStream(lastBuiltRom)) {
                output.write(rom);
            }
            printOutput("[BUILD SUCCESS] " + lastBuiltRom.getAbsolutePath() + "\n");
            printOutput("[BUILD SUCCESS] " + rom.length + " bytes | " + compilerVersion + "\n");
            new AlertDialog.Builder(this)
                    .setTitle("Build successful")
                    .setMessage("Created main.gb (" + rom.length + " bytes).\n\nCompiler: " + compilerVersion)
                    .setPositiveButton("RUN", (dialog, which) -> launchEmulator(lastBuiltRom))
                    .setNeutralButton("EXPORT ROM", (dialog, which) -> exportRomPicker())
                    .setNegativeButton("CLOSE", null)
                    .show();
            Toast.makeText(this, "Game Boy ROM built", Toast.LENGTH_SHORT).show();
        } catch (Exception error) {
            printOutput("[BUILD ERROR] Could not save ROM: " + error.getMessage() + "\n");
        }
    }

    private void openRomPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/octet-stream", "application/x-gameboy-rom"});
        startActivityForResult(intent, OPEN_ROM);
    }

    private void runEmulator() {
        if (lastBuiltRom != null && lastBuiltRom.isFile() && lastBuiltRom.length() > 0) {
            launchEmulator(lastBuiltRom);
        } else {
            openRomPicker();
        }
    }

    private void launchEmulator(File romFile) {
        try {
            Intent intent = new Intent(this, EmulatorActivity.class);
            intent.putExtra("rom_path", romFile.getAbsolutePath());
            startActivity(intent);
            printOutput("Launching built ROM in embedded Game Boy emulator...\n");
        } catch (Exception e) {
            printOutput("Could not launch emulator: " + e.getMessage() + "\n");
            Toast.makeText(this, "Emulator could not be opened", Toast.LENGTH_SHORT).show();
        }
    }

    private void launchEmulator(Uri uri) {
        try {
            Intent intent = new Intent(this, EmulatorActivity.class);
            intent.setData(uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
            printOutput("Launching imported ROM in embedded Game Boy emulator...\n");
        } catch (Exception e) {
            printOutput("Could not launch emulator: " + e.getMessage() + "\n");
            Toast.makeText(this, "Emulator could not be opened", Toast.LENGTH_SHORT).show();
        }
    }

    private void exportRomPicker() {
        if (lastBuiltRom == null || !lastBuiltRom.isFile()) {
            Toast.makeText(this, "Build a ROM first", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            pendingRom = lastBuiltRomBytes == null ? null : lastBuiltRomBytes.clone();
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/octet-stream");
            intent.putExtra(Intent.EXTRA_TITLE, "main.gb");
            startActivityForResult(intent, SAVE_ROM);
        } catch (Exception e) {
            printOutput("[EXPORT] " + e.getMessage() + "\n");
        }
    }

    private void inspectRom(Uri uri) {
        try {
            byte[] rom = readUri(uri);
            if (rom.length < 0x150) {
                printOutput("ROM rejected: file is too small to contain a Game Boy header.\n");
                return;
            }
            StringBuilder title = new StringBuilder();
            for (int i = 0x134; i <= 0x143; i++) {
                int value = rom[i] & 0xFF;
                if (value == 0) break;
                if (value >= 32 && value <= 126) title.append((char) value);
            }
            int type = rom[0x147] & 0xFF;
            int romSize = rom[0x148] & 0xFF;
            int ramSize = rom[0x149] & 0xFF;
            String info = "ROM: " + queryDisplayName(uri)
                    + "\nTitle: " + (title.length() == 0 ? "Unknown" : title)
                    + "\nFile size: " + rom.length + " bytes"
                    + "\nCartridge type: 0x" + Integer.toHexString(type).toUpperCase()
                    + "\nROM size code: 0x" + Integer.toHexString(romSize).toUpperCase()
                    + "\nRAM size code: 0x" + Integer.toHexString(ramSize).toUpperCase()
                    + "\n\nROM header looks readable.\nEmbedded gameplay is not available in this build yet.";
            printOutput("\n[ROM INSPECTOR]\n" + info + "\n");
            new AlertDialog.Builder(this).setTitle("Game Boy ROM")
                    .setMessage(info).setPositiveButton("OK", null).show();
        } catch (Exception e) {
            printOutput("ROM open failed: " + e.getMessage() + "\n");
        }
    }

    private void applySyntaxHighlighting() {
        if (editor == null || highlighting) return;
        String source = editor.input.getText().toString();
        if (source.isEmpty()) return;
        highlighting = true;
        int cursor = Math.max(0, editor.input.getSelectionStart());
        android.text.SpannableString styled = new android.text.SpannableString(source);
        paintMatches(styled, source, Pattern.compile("//[^\n]*|/\\*[\\s\\S]*?\\*/"), 0xFF72A36D);
        paintMatches(styled, source, Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'"), 0xFFD7BA7D);
        paintMatches(styled, source, Pattern.compile("#\\s*\\w+"), 0xFF80D8FF);
        paintMatches(styled, source, Pattern.compile("\\b(typedef|struct|enum|const|volatile|static|extern|unsigned|signed|void|char|short|int|long|float|double|return|if|else|for|while|do|switch|case|break|continue|sizeof)\\b"), 0xFF55DDEE);
        paintMatches(styled, source, Pattern.compile("\\b(DISPLAY_ON|DISPLAY_OFF|SHOW_BKG|SHOW_SPRITES|wait_vbl_done|joypad|set_bkg_data|set_bkg_tiles|set_sprite_data|set_sprite_tile|move_sprite)\\b"), 0xFFFFD166);
        paintMatches(styled, source, Pattern.compile("\\b[0-9]+\\b"), 0xFFC792EA);
        editor.input.setText(styled);
        editor.input.setSelection(Math.min(cursor, styled.length()));
        highlighting = false;
    }

    private void paintMatches(android.text.SpannableString text, String source, Pattern pattern, int color) {
        Matcher matcher = pattern.matcher(source);
        while (matcher.find()) {
            text.setSpan(new android.text.style.ForegroundColorSpan(color), matcher.start(), matcher.end(),
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void updateStatus() {
        if (editor == null || statusLine == null) return;
        int cursor = Math.max(0, editor.input.getSelectionStart());
        android.text.Layout layout = editor.input.getLayout();
        int line = 1;
        int column = 1;
        if (layout != null) {
            line = layout.getLineForOffset(Math.min(cursor, editor.input.length())) + 1;
            column = cursor - layout.getLineStart(line - 1) + 1;
        } else {
            String before = editor.input.getText().toString().substring(0, Math.min(cursor, editor.input.length()));
            for (int i = 0; i < before.length(); i++) if (before.charAt(i) == '\n') line++;
            int last = before.lastIndexOf('\n');
            column = before.length() - last;
        }
        statusLine.setText("Ln " + line + "  Col " + column + "  INS  UTF-8");
    }

    private void updateFileTitle() {
        if (fileTitle != null) fileTitle.setText(currentName);
    }

    private void printOutput(String message) {
        if (outputText != null) outputText.append(message);
    }

    private void writeText(File file, String value) throws Exception {
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        try (FileOutputStream stream = new FileOutputStream(file)) {
            stream.write(value.getBytes(StandardCharsets.UTF_8));
        }
    }

    private String defaultSource() {
        return "#include <gb/gb.h>\n#include <stdio.h>\n\nvoid main(void)\n{\n    DISPLAY_ON;\n    SHOW_BKG;\n\n    printf(\"Hello, Game Boy!\");\n\n    while (1)\n    {\n        wait_vbl_done();\n    }\n}\n";
    }

    private String inputExample() {
        return "#include <gb/gb.h>\n#include <stdio.h>\n\nvoid main(void)\n{\n    UINT8 keys;\n    DISPLAY_ON;\n    SHOW_BKG;\n\n    while (1)\n    {\n        keys = joypad();\n        if (keys & J_A) printf(\"A pressed\");\n        if (keys & J_B) printf(\"B pressed\");\n        wait_vbl_done();\n    }\n}\n";
    }

    private String tileExample() {
        return "#include <gb/gb.h>\n\nconst unsigned char tile_data[] = {\n    0x00, 0x00, 0x7E, 0x7E,\n    0x42, 0x42, 0x7E, 0x7E,\n    0x18, 0x18, 0x3C, 0x3C,\n    0x24, 0x24, 0x42, 0x42\n};\n\nvoid main(void)\n{\n    set_bkg_data(0, 1, tile_data);\n    DISPLAY_ON;\n    SHOW_BKG;\n    while (1) wait_vbl_done();\n}\n";
    }

    private String makefileSource() {
        return "GBDK_HOME ?= $(GBDK_ROOT)\nLCC = $(GBDK_HOME)/bin/lcc\n\nall: main.gb\n\nmain.gb: main.c\n\t$(LCC) -o $@ $<\n\nclean:\n\trm -f *.gb *.o *.ihx *.asm *.lst *.map *.noi\n";
    }

    private void saveDraft() {
        if (editor == null || prefs == null) return;
        prefs.edit()
                .putString("draft", editor.input.getText().toString())
                .putString("file_name", currentName)
                .apply();
    }

    @Override
    protected void onPause() {
        saveDraft();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (compiler != null) {
            compiler.destroy();
            compiler = null;
        }
        super.onDestroy();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            boolean ctrl = event.isCtrlPressed();
            if (ctrl && code == KeyEvent.KEYCODE_S) { saveCurrent(); return true; }
            if (ctrl && code == KeyEvent.KEYCODE_O) { openSourcePicker(); return true; }
            if (ctrl && code == KeyEvent.KEYCODE_N) { newFile(); return true; }
            if (ctrl && code == KeyEvent.KEYCODE_F) { showFindDialog(); return true; }
            if (ctrl && code == KeyEvent.KEYCODE_B) { buildProject(); return true; }
            if (code == KeyEvent.KEYCODE_F1) { showApiHelp(); return true; }
            if (code == KeyEvent.KEYCODE_F2) { saveCurrent(); return true; }
            if (code == KeyEvent.KEYCODE_F3) { openSourcePicker(); return true; }
            if (code == KeyEvent.KEYCODE_F9) { buildProject(); return true; }
            if (code == KeyEvent.KEYCODE_F10) { runEmulator(); return true; }
        }
        return super.dispatchKeyEvent(event);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        return view;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
