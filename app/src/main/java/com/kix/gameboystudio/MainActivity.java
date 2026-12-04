package com.kix.gameboystudio;

import android.app.Activity;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.animation.AlphaAnimation;
import android.view.animation.DecelerateInterpolator;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.provider.OpenableColumns;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int OPEN_SOURCE = 100;
    private static final int SAVE_SOURCE = 101;
    private static final int OPEN_ROM = 102;
    private static final int SAVE_ROM = 103;

    private LinearLayout root;
    private FrameLayout appContainer;
    private boolean autoIndenting = false;
    private boolean programmaticEdit = false;
    private int lastChangeStart = -1;
    private int lastChangeBefore = 0;
    private int lastChangeCount = 0;
    private CodeEditorView editor;
    private TextView fileTitle;
    private TextView statusLine;
    private final StringBuilder buildMessages = new StringBuilder();
    private LinearLayout fileTabs;
    private File projectDirectory;
    private Runnable editorAssistRunnable;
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
    private PopupWindow completionPopup;
    private LinearLayout completionList;
    private ArrayList<CompletionEntry> currentSuggestions = new ArrayList<>();
    private int completionSelection = 0;
    private boolean applyingCompletion = false;

    private static class CompletionEntry {
        final String name;
        final String kind;
        final String description;
        final String insertText;
        final int cursorOffset;

        CompletionEntry(String name, String kind, String description) {
            this(name, kind, description, null);
        }

        CompletionEntry(String name, String kind, String description, String snippet) {
            this.name = name;
            this.kind = kind;
            this.description = description;
            int marker = snippet == null ? -1 : snippet.indexOf("$CURSOR$");
            if (marker >= 0) {
                this.insertText = snippet.substring(0, marker) + snippet.substring(marker + 8);
                this.cursorOffset = marker;
            } else {
                this.insertText = snippet;
                this.cursorOffset = snippet == null ? -1 : snippet.length();
            }
        }
    }

    private static final String[][] BUILTIN_COMPLETIONS = {
            {"void","Type","No return value"}, {"char","Type","Character"}, {"int","Type","Integer"},
            {"unsigned","Keyword","Unsigned modifier"}, {"signed","Keyword","Signed modifier"},
            {"short","Type","Short integer"}, {"long","Type","Long integer"}, {"float","Type","Floating point"},
            {"double","Type","Double precision"}, {"const","Keyword","Read-only qualifier"},
            {"static","Keyword","Static storage"}, {"volatile","Keyword","Volatile qualifier"},
            {"struct","Keyword","Structure"}, {"enum","Keyword","Enumeration"}, {"typedef","Keyword","Type alias"},
            {"if","Keyword","Conditional"}, {"else","Keyword","Alternative branch"}, {"switch","Keyword","Switch statement"},
            {"case","Keyword","Switch case"}, {"default","Keyword","Default case"}, {"for","Keyword","For loop"},
            {"while","Keyword","While loop"}, {"do","Keyword","Do-while loop"}, {"break","Keyword","Exit loop"},
            {"continue","Keyword","Next iteration"}, {"return","Keyword","Return value"}, {"sizeof","Keyword","Size in bytes"},
            {"UINT8","Type","Unsigned 8-bit value"}, {"INT8","Type","Signed 8-bit value"},
            {"UINT16","Type","Unsigned 16-bit value"}, {"INT16","Type","Signed 16-bit value"},
            {"BYTE","Type","8-bit byte"}, {"UBYTE","Type","Unsigned byte"}, {"WORD","Type","16-bit word"},
            {"BOOLEAN","Type","Boolean value"}, {"TRUE","Constant","True value"}, {"FALSE","Constant","False value"},
            {"DISPLAY_ON","Macro","Enable LCD"}, {"DISPLAY_OFF","Macro","Disable LCD"},
            {"SHOW_BKG","Macro","Show background"}, {"HIDE_BKG","Macro","Hide background"},
            {"SHOW_WIN","Macro","Show window layer"}, {"HIDE_WIN","Macro","Hide window layer"},
            {"SHOW_SPRITES","Macro","Show sprites"}, {"HIDE_SPRITES","Macro","Hide sprites"},
            {"SPRITES_8x8","Macro","Use 8x8 sprites"}, {"SPRITES_8x16","Macro","Use 8x16 sprites"},
            {"J_A","Constant","A button mask"}, {"J_B","Constant","B button mask"},
            {"J_SELECT","Constant","Select button mask"}, {"J_START","Constant","Start button mask"},
            {"J_UP","Constant","Up button mask"}, {"J_DOWN","Constant","Down button mask"},
            {"J_LEFT","Constant","Left button mask"}, {"J_RIGHT","Constant","Right button mask"},
            {"joypad","Function","Read controller buttons"}, {"waitpad","Function","Wait for a button"},
            {"waitpadup","Function","Wait until buttons are released"}, {"wait_vbl_done","Function","Wait for VBlank"},
            {"set_bkg_data","Function","Upload background tile graphics"}, {"set_bkg_tiles","Function","Write background map"},
            {"set_win_data","Function","Upload window tile graphics"}, {"set_win_tiles","Function","Write window map"},
            {"set_sprite_data","Function","Upload sprite graphics"}, {"set_sprite_tile","Function","Assign sprite tile"},
            {"move_sprite","Function","Move a hardware sprite"}, {"scroll_bkg","Function","Scroll background"},
            {"scroll_win","Function","Scroll window layer"}, {"move_win","Function","Move window layer"},
            {"set_bkg_palette","Function","Set background palette"}, {"set_sprite_palette","Function","Set sprite palette"},
            {"set_palette","Function","Set display palettes"}, {"printf","Function","Print formatted text"},
            {"sprintf","Function","Format text into a buffer"}, {"puts","Function","Print a string"},
            {"putchar","Function","Print one character"}, {"rand","Function","Generate pseudo-random number"},
            {"srand","Function","Set random seed"}, {"memcpy","Function","Copy memory"},
            {"memset","Function","Fill memory"}, {"memcmp","Function","Compare memory"},
            {"strlen","Function","String length"}, {"strcmp","Function","Compare strings"},
            {"strcpy","Function","Copy a string"}, {"abs","Function","Absolute value"},
            {"main","Function","Program entry point"},
            {"goto","Keyword","Jump to a label"}, {"extern","Keyword","External declaration"},
            {"register","Keyword","Register storage hint"}, {"inline","Keyword","Inline function hint"},
            {"restrict","Keyword","Pointer aliasing hint"}, {"union","Keyword","Shared memory type"},
            {"_Bool","Type","Boolean integer type"}, {"size_t","Type","Unsigned size type"},
            {"NULL","Constant","Null pointer constant"}, {"delay","Function","Wait for milliseconds"},
            {"move_bkg","Function","Move the background layer"}, {"get_bkg_xy_addr","Function","Background map address"},
            {"get_win_xy_addr","Function","Window map address"}, {"disable_interrupts","Function","Disable interrupts"},
            {"enable_interrupts","Function","Enable interrupts"}, {"add_VBL","Function","Register VBlank handler"},
            {"remove_VBL","Function","Remove VBlank handler"}, {"add_LCD","Function","Register LCD handler"},
            {"remove_LCD","Function","Remove LCD handler"}, {"set_sprite_prop","Function","Set sprite properties"},
            {"set_bkg_palette_entry","Function","Set a background palette entry"},
            {"set_sprite_palette_entry","Function","Set a sprite palette entry"},
            {"set_bkg_submap","Function","Copy part of a background map"},
            {"memmove","Function","Copy overlapping memory regions"}, {"strcat","Function","Append a string"},
            {"strncpy","Function","Copy a limited number of characters"}, {"atoi","Function","Convert text to integer"},
            {"NR10_REG","Register","Channel 1 frequency sweep"}, {"NR11_REG","Register","Channel 1 duty and length"},
            {"NR12_REG","Register","Channel 1 envelope"}, {"NR13_REG","Register","Channel 1 frequency low"},
            {"NR14_REG","Register","Channel 1 trigger and frequency high"},
            {"NR21_REG","Register","Channel 2 duty and length"}, {"NR22_REG","Register","Channel 2 envelope"},
            {"NR23_REG","Register","Channel 2 frequency low"}, {"NR24_REG","Register","Channel 2 trigger and frequency high"},
            {"NR30_REG","Register","Channel 3 DAC enable"}, {"NR31_REG","Register","Channel 3 length"},
            {"NR32_REG","Register","Channel 3 output level"}, {"NR33_REG","Register","Channel 3 frequency low"},
            {"NR34_REG","Register","Channel 3 trigger and frequency high"},
            {"NR41_REG","Register","Channel 4 length"}, {"NR42_REG","Register","Channel 4 envelope"},
            {"NR43_REG","Register","Channel 4 noise parameters"}, {"NR44_REG","Register","Channel 4 trigger"},
            {"NR50_REG","Register","Master volume"}, {"NR51_REG","Register","Stereo channel routing"},
            {"NR52_REG","Register","APU power and status"},
            {"REG_NR10","Register","DMG sound register FF10"}, {"REG_NR11","Register","DMG sound register FF11"},
            {"REG_NR12","Register","DMG sound register FF12"}, {"REG_NR13","Register","DMG sound register FF13"},
            {"REG_NR14","Register","DMG sound register FF14"}, {"REG_NR21","Register","DMG sound register FF16"},
            {"REG_NR22","Register","DMG sound register FF17"}, {"REG_NR24","Register","DMG sound register FF19"},
            {"REG_NR30","Register","DMG sound register FF1A"}, {"REG_NR32","Register","DMG sound register FF1C"},
            {"REG_NR34","Register","DMG sound register FF1E"}, {"REG_NR41","Register","DMG sound register FF20"},
            {"REG_NR42","Register","DMG sound register FF21"}, {"REG_NR43","Register","DMG sound register FF22"},
            {"REG_NR44","Register","DMG sound register FF23"}, {"REG_NR50","Register","DMG sound register FF24"},
            {"REG_NR51","Register","DMG sound register FF25"}, {"REG_NR52","Register","DMG sound register FF26"},
            {"set_bkg_submap","Function","Copy part of a background map"},
            {"set_bkg_palette_entry","Function","Set one background palette entry"},
            {"set_sprite_palette_entry","Function","Set one sprite palette entry"},
            {"get_bkg_xy_addr","Function","Get a background map cell address"},
            {"get_win_xy_addr","Function","Get a window map cell address"},
            {"memmove","Function","Copy overlapping memory regions"},
            {"strcat","Function","Append a string"}, {"strncpy","Function","Copy a limited string"},
            {"INT8_MIN","Constant","Minimum signed 8-bit value"}, {"INT8_MAX","Constant","Maximum signed 8-bit value"},
            {"UINT8_MAX","Constant","Maximum unsigned 8-bit value"},
            {"INT16_MIN","Constant","Minimum signed 16-bit value"}, {"INT16_MAX","Constant","Maximum signed 16-bit value"},
            {"UINT16_MAX","Constant","Maximum unsigned 16-bit value"}
    };

    private static final String[][] CODE_SNIPPETS = {
            {"fori","Snippet","Indexed for-loop with the cursor inside",
                    "for (UINT8 i = 0; i < 10; i++) {\n    $CURSOR$\n}"},
            {"ifblock","Snippet","Conditional block",
                    "if (condition) {\n    $CURSOR$\n}"},
            {"whileblock","Snippet","While-loop block",
                    "while (condition) {\n    $CURSOR$\n}"},
            {"game_loop","Snippet","Input, update and frame-wait template",
                    "while (1) {\n    UINT8 keys = joypad();\n    $CURSOR$\n    wait_vbl_done();\n}"},
            {"gbmain","Snippet","Complete Game Boy main-loop template",
                    "void main(void) {\n    DISPLAY_ON;\n    SHOW_BKG;\n    $CURSOR$\n    while (1) {\n        wait_vbl_done();\n    }\n}"},
            {"sprite_setup","Snippet","Upload a sprite tile and place sprite zero",
                    "set_sprite_data(0, 1, sprite_tiles);\nset_sprite_tile(0, 0);\nmove_sprite(0, 80, 72);\n$CURSOR$"},
            {"background_setup","Snippet","Upload background tiles and a map",
                    "set_bkg_data(0, 1, background_tiles);\nset_bkg_tiles(0, 0, 20, 18, background_map);\n$CURSOR$"},
            {"sound_beep","Snippet","Set up channel one and trigger a square-wave beep",
                    "REG_NR52 = 0x80;\nREG_NR50 = 0x77;\nREG_NR51 = 0x11;\nREG_NR11 = 0x80;\nREG_NR12 = 0xF3;\nREG_NR13 = 0x00;\nREG_NR14 = 0x87;\n$CURSOR$"}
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
        initializeWorkspace();
        applyPalette();
        buildInterface();
        initializeCompiler();

        String draft = prefs.getString("draft", null);
        if (draft != null && !draft.isEmpty()) {
            currentName = prefs.getString("file_name", currentName);
            setEditorText(draft);
        } else {
            try { setEditorText(currentFile != null && currentFile.isFile()
                    ? readLocalText(currentFile) : defaultSource()); }
            catch (Exception error) { setEditorText(defaultSource()); }
        }
        updateFileTitle();
        applySyntaxHighlighting();
        updateStatus();
        renderFileTabs();
        printOutput("KIX Game Boy Studio 1.9.0 ready.\n26 editor themes, C learning guide, multi-file workspace and KIX Sky Raid air-combat game.\n");
    }

    private void initializeWorkspace() {
        File projectsRoot = new File(getFilesDir(), "projects");
        if (!projectsRoot.exists()) projectsRoot.mkdirs();
        projectDirectory = new File(projectsRoot, "HelloGameBoy");
        String savedDirectory = prefs.getString("project_dir", null);
        if (savedDirectory != null && !savedDirectory.isEmpty()) {
            try {
                File candidate = new File(savedDirectory).getCanonicalFile();
                String rootPath = projectsRoot.getCanonicalPath() + File.separator;
                if (candidate.getPath().startsWith(rootPath)) projectDirectory = candidate;
            } catch (Exception ignored) { }
        }
        if (!projectDirectory.exists()) projectDirectory.mkdirs();
        File mainFile = new File(projectDirectory, "main.c");
        if (!mainFile.exists()) {
            try { writeText(mainFile, defaultSource()); } catch (Exception ignored) { }
        }
        currentFile = mainFile;
        String activePath = prefs.getString("active_file", null);
        if (activePath != null && !activePath.isEmpty()) {
            try {
                File candidate = new File(activePath).getCanonicalFile();
                if (candidate.getParentFile() != null
                        && candidate.getParentFile().equals(projectDirectory.getCanonicalFile())
                        && candidate.isFile()) currentFile = candidate;
            } catch (Exception ignored) { }
        }
        currentUri = null;
        currentName = currentFile.getName();
        prefs.edit().putString("project_dir", projectDirectory.getAbsolutePath())
                .putString("active_file", currentFile.getAbsolutePath()).apply();
    }

    private String readLocalText(File file) throws Exception {
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) content.append(line).append('\n');
        }
        return content.toString();
    }

    private void setEditorText(String value) {
        if (editor == null) return;
        programmaticEdit = true;
        try {
            editor.input.setText(value == null ? "" : value);
            editor.input.setSelection(editor.input.length());
        } finally { programmaticEdit = false; }
        updateStatus();
        scheduleEditorAssist();
    }

    private void scheduleEditorAssist() {
        if (editor == null) return;
        if (editorAssistRunnable == null) {
            editorAssistRunnable = new Runnable() {
                @Override public void run() {
                    if (editor == null || isFinishing() || isDestroyed()) return;
                    android.text.Editable editable = editor.input.getText();
                    int composingStart = android.view.inputmethod.BaseInputConnection.getComposingSpanStart(editable);
                    int composingEnd = android.view.inputmethod.BaseInputConnection.getComposingSpanEnd(editable);
                    if (composingStart >= 0 && composingEnd >= composingStart) {
                        editor.input.postDelayed(this, 120);
                        return;
                    }
                    applySyntaxHighlighting();
                    updateStatus();
                    updateAutoComplete();
                }
            };
        }
        editor.input.removeCallbacks(editorAssistRunnable);
        editor.input.postDelayed(editorAssistRunnable, 100);
    }

    private void setExtendedPalette(int n, int d, int a, int f, int y, int mt, int mb,
                                    int tb, int bc, int bb, int gu, int hi, int ob, int ot,
                                    int sb, int st, int cb, int cbar) {
        navy = n; deepBlue = d; cyan = a; white = f; yellow = y;
        menuText = mt; menuBarColor = mb; toolBarColor = tb;
        buttonColor = bc; buttonBorderColor = bb; gutterColor = gu; hintColor = hi;
        outputBackgroundColor = ob; outputTextColor = ot;
        statusBackgroundColor = sb; statusTextColor = st;
        completionBackgroundColor = cb; completionBarBackgroundColor = cbar;
    }

    private boolean applyExtendedPalette(String id) {
        switch (id) {
            case "classic-c64":
                setExtendedPalette(0xFF352879,0xFF241B5B,0xFF80D8FF,0xFFE7E4FF,0xFFFFD866,0xFFFFFFFF,0xFF6B5CA5,0xFF30276F,0xFF51459A,0xFF9A8BE0,0xFF241B5B,0xFFAAA1D1,0xFF100E25,0xFFB8F2E6,0xFF51459A,0xFFFFFFFF,0xFF30276F,0xFF352879); return true;
            case "classic-dos":
                setExtendedPalette(0xFF000000,0xFF101010,0xFF55FF55,0xFFDDDDDD,0xFFFFFF55,0xFFDDDDDD,0xFF5555AA,0xFF222222,0xFF333333,0xFF55AA55,0xFF101010,0xFFAAAAAA,0xFF050505,0xFF55FF55,0xFF5555AA,0xFFFFFFFF,0xFF222222,0xFF000000); return true;
            case "amber":
                setExtendedPalette(0xFF211707,0xFF130D04,0xFFFFB52E,0xFFFFE3A3,0xFFFFCF67,0xFFFFE3A3,0xFF76501A,0xFF33220C,0xFF563A13,0xFFD79B35,0xFF130D04,0xFFB9975A,0xFF080602,0xFFFFC96B,0xFF76501A,0xFFFFFFFF,0xFF33220C,0xFF211707); return true;
            case "matrix":
                setExtendedPalette(0xFF03150B,0xFF010A05,0xFF00F078,0xFFD7FFE8,0xFF8CFFB1,0xFFD7FFE8,0xFF07552C,0xFF032B18,0xFF075B30,0xFF00D96B,0xFF010A05,0xFF70B98B,0xFF000603,0xFF70FF9F,0xFF07552C,0xFFFFFFFF,0xFF032B18,0xFF03150B); return true;
            case "dracula":
                setExtendedPalette(0xFF282A36,0xFF191A24,0xFF8BE9FD,0xFFF8F8F2,0xFFFFD866,0xFFF8F8F2,0xFF44475A,0xFF303341,0xFF45495C,0xFFBD93F9,0xFF191A24,0xFF9EA3B8,0xFF171821,0xFF8BE9FD,0xFF44475A,0xFFFFFFFF,0xFF303341,0xFF282A36); return true;
            case "monokai":
                setExtendedPalette(0xFF272822,0xFF1D1E19,0xFFA6E22E,0xFFF8F8F2,0xFFE6DB74,0xFFF8F8F2,0xFF49483E,0xFF34352E,0xFF49483E,0xFFA6E22E,0xFF1D1E19,0xFF9B9B8C,0xFF161711,0xFFA6E22E,0xFF49483E,0xFFFFFFFF,0xFF34352E,0xFF272822); return true;
            case "nord":
                setExtendedPalette(0xFF2E3440,0xFF242A34,0xFF88C0D0,0xFFECEFF4,0xFFEBCB8B,0xFFECEFF4,0xFF434C5E,0xFF353E4D,0xFF434C5E,0xFF81A1C1,0xFF242A34,0xFF9AA7B7,0xFF202630,0xFFA3BE8C,0xFF434C5E,0xFFFFFFFF,0xFF353E4D,0xFF2E3440); return true;
            case "solarized":
                setExtendedPalette(0xFF002B36,0xFF001F27,0xFF2AA198,0xFFEEE8D5,0xFFB58900,0xFFEEE8D5,0xFF586E75,0xFF073642,0xFF124B58,0xFF2AA198,0xFF001F27,0xFF93A1A1,0xFF00171D,0xFF859900,0xFF586E75,0xFFFFFFFF,0xFF073642,0xFF002B36); return true;
            case "gruvbox":
                setExtendedPalette(0xFF282828,0xFF1D2021,0xFF83A598,0xFFEBDBB2,0xFFFABD2F,0xFFEBDBB2,0xFF504945,0xFF3C3836,0xFF504945,0xFFB8BB26,0xFF1D2021,0xFFA89984,0xFF171819,0xFFB8BB26,0xFF504945,0xFFFFFFFF,0xFF3C3836,0xFF282828); return true;
            case "cyberpunk":
                setExtendedPalette(0xFF170B2B,0xFF0D061A,0xFF00F5FF,0xFFFFF0FA,0xFFFF3CAC,0xFFFFF0FA,0xFF512080,0xFF291044,0xFF42146B,0xFFFF3CAC,0xFF0D061A,0xFFB78CCB,0xFF080311,0xFF00F5FF,0xFF512080,0xFFFFFFFF,0xFF291044,0xFF170B2B); return true;
            case "rose":
                setExtendedPalette(0xFF2A1722,0xFF1C0E16,0xFFFF91B5,0xFFFFEAF1,0xFFFFC1D6,0xFFFFEAF1,0xFF713C55,0xFF3D2030,0xFF653348,0xFFDF82A4,0xFF1C0E16,0xFFC28DA2,0xFF120910,0xFFFFB7CD,0xFF713C55,0xFFFFFFFF,0xFF3D2030,0xFF2A1722); return true;
            case "slate":
                setExtendedPalette(0xFF202A36,0xFF141C25,0xFF9CC3D5,0xFFE6EDF3,0xFFFFC857,0xFFE6EDF3,0xFF405366,0xFF293746,0xFF405366,0xFF83AFC2,0xFF141C25,0xFF91A3B5,0xFF0E141B,0xFFB5D5E3,0xFF405366,0xFFFFFFFF,0xFF293746,0xFF202A36); return true;
            case "mint":
                setExtendedPalette(0xFF122A27,0xFF0A1B19,0xFF71E0C1,0xFFE5FFF6,0xFFFFD18C,0xFFE5FFF6,0xFF28685A,0xFF193E37,0xFF28685A,0xFF71E0C1,0xFF0A1B19,0xFF8EBFB2,0xFF06110F,0xFF9AF0D3,0xFF28685A,0xFFFFFFFF,0xFF193E37,0xFF122A27); return true;
            case "sunset":
                setExtendedPalette(0xFF2A1B2E,0xFF1B1120,0xFFFFA66D,0xFFFFE9D8,0xFFFFD166,0xFFFFE9D8,0xFF70405D,0xFF3C2539,0xFF70405D,0xFFFFA66D,0xFF1B1120,0xFFC29A9A,0xFF120B16,0xFFFFB77D,0xFF70405D,0xFFFFFFFF,0xFF3C2539,0xFF2A1B2E); return true;
            case "ice":
                setExtendedPalette(0xFF102638,0xFF091B2A,0xFF86DCFF,0xFFEAF8FF,0xFFB7E5F5,0xFFEAF8FF,0xFF285675,0xFF18384F,0xFF285675,0xFF86DCFF,0xFF091B2A,0xFF91B9CC,0xFF050F18,0xFF9EDFFF,0xFF285675,0xFFFFFFFF,0xFF18384F,0xFF102638); return true;
            case "paper":
                setExtendedPalette(0xFFF2EBDD,0xFFE7DDC9,0xFF8E5A3C,0xFF342B25,0xFFB36B35,0xFFFFFFFF,0xFF79543D,0xFF5D4434,0xFF8E5A3C,0xFFB98555,0xFFE7DDC9,0xFF88796B,0xFFFAF6EC,0xFF4F6B48,0xFF79543D,0xFFFFFFFF,0xFFE7DDC9,0xFFF2EBDD); return true;
            case "terminal":
                setExtendedPalette(0xFF101010,0xFF070707,0xFF33DD66,0xFFE0FFE8,0xFF77FF99,0xFFE0FFE8,0xFF343434,0xFF202020,0xFF303030,0xFF33DD66,0xFF070707,0xFF929292,0xFF000000,0xFF66F08C,0xFF343434,0xFFFFFFFF,0xFF202020,0xFF101010); return true;
            case "blueprint":
                setExtendedPalette(0xFF0B2B4B,0xFF071D35,0xFF7FDBFF,0xFFE9F7FF,0xFFFFD166,0xFFE9F7FF,0xFF1B5A86,0xFF103B62,0xFF1B5A86,0xFF7FDBFF,0xFF071D35,0xFF8FB8D0,0xFF041426,0xFF9BDBF5,0xFF1B5A86,0xFFFFFFFF,0xFF103B62,0xFF0B2B4B); return true;
            case "retro-red":
                setExtendedPalette(0xFF2B1114,0xFF19090C,0xFFFF7777,0xFFFFE8E8,0xFFFFC46B,0xFFFFE8E8,0xFF702A35,0xFF3D1820,0xFF702A35,0xFFEA6878,0xFF19090C,0xFFC08C91,0xFF100507,0xFFFF9CA5,0xFF702A35,0xFFFFFFFF,0xFF3D1820,0xFF2B1114); return true;
            case "forest":
                setExtendedPalette(0xFF17271B,0xFF0C1810,0xFFA8D58D,0xFFEAF4E2,0xFFE8C77A,0xFFEAF4E2,0xFF405F3B,0xFF243C29,0xFF405F3B,0xFFA8D58D,0xFF0C1810,0xFFA0B493,0xFF071009,0xFFBBDD9A,0xFF405F3B,0xFFFFFFFF,0xFF243C29,0xFF17271B); return true;
            default: return false;
        }
    }

    private void applyPalette() {
        if (applyExtendedPalette(themeId)) {
            turboTheme = "turbo".equals(themeId);
            return;
        }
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
        titleBar.addView(text("1.9.0", 11, yellow, true));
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
        addTool(tools, "FILES", this::showProjectFiles);
        addTool(tools, "NEW", this::newFile);
        addTool(tools, "TAB", this::insertTab);
        addTool(tools, "OPEN", this::openSourcePicker);
        addTool(tools, "SAVE", this::saveCurrent);
        addTool(tools, "BUILD", this::buildProject);
        addTool(tools, "RUN", this::runEmulator);
        addTool(tools, "API", this::showApiHelp);
        addTool(tools, "GUIDE", this::showGuide);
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

        HorizontalScrollView fileTabsScroll = new HorizontalScrollView(this);
        fileTabsScroll.setHorizontalScrollBarEnabled(false);
        fileTabsScroll.setBackgroundColor(toolBarColor);
        fileTabs = new LinearLayout(this);
        fileTabs.setGravity(Gravity.CENTER_VERTICAL);
        fileTabs.setPadding(dp(4), dp(2), dp(4), dp(2));
        fileTabsScroll.addView(fileTabs);
        root.addView(fileTabsScroll, new LinearLayout.LayoutParams(-1, dp(34)));

        editor = new CodeEditorView(this, navy, white, cyan, gutterColor, hintColor);
        editor.setLineNumbersVisible(lineNumbers);
        editor.setFontSize(fontSize);
        editor.input.setHorizontallyScrolling(!wordWrap);
        editor.input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!programmaticEdit) {
                    lastChangeStart = start;
                    lastChangeBefore = before;
                    lastChangeCount = count;
                }
                if (!highlighting && !autoIndenting && !programmaticEdit) {
                    updateStatus();
                    scheduleEditorAssist();
                }
            }
            @Override public void afterTextChanged(android.text.Editable s) {
                if (programmaticEdit || autoIndenting || editor == null || lastChangeBefore != 0
                        || lastChangeCount != 1 || lastChangeStart < 0 || lastChangeStart >= s.length()) return;
                char typed = s.charAt(lastChangeStart);
                int cursor = editor.input.getSelectionStart();

                if ((typed == '}' || typed == ')' || typed == ']' || typed == '"' || typed == '\'')
                        && cursor == lastChangeStart + 1 && cursor < s.length() && s.charAt(cursor) == typed) {
                    programmaticEdit = true;
                    try {
                        s.delete(lastChangeStart, lastChangeStart + 1);
                        editor.input.setSelection(lastChangeStart + 1);
                    } finally { programmaticEdit = false; }
                    scheduleEditorAssist();
                    return;
                }

                char closing = typed == '{' ? '}' : typed == '(' ? ')'
                        : typed == '[' ? ']' : typed == '"' ? '"'
                        : typed == '\'' ? '\'' : 0;
                if (closing != 0 && cursor == lastChangeStart + 1
                        && (cursor >= s.length() || s.charAt(cursor) != closing)) {
                    programmaticEdit = true;
                    try {
                        s.insert(cursor, String.valueOf(closing));
                        editor.input.setSelection(cursor);
                    } finally { programmaticEdit = false; }
                    scheduleEditorAssist();
                    return;
                }

                if (typed != '\n') return;
                int previousLineStart = s.toString().lastIndexOf('\n', lastChangeStart - 1) + 1;
                int indentEnd = previousLineStart;
                while (indentEnd < lastChangeStart) {
                    char ch = s.charAt(indentEnd);
                    if (ch != ' ' && ch != '\t') break;
                    indentEnd++;
                }
                String indentation = s.subSequence(previousLineStart, indentEnd).toString();
                int insertionPoint = lastChangeStart + 1;
                boolean expandBlock = lastChangeStart > previousLineStart
                        && s.subSequence(previousLineStart, lastChangeStart).toString().trim().endsWith("{")
                        && insertionPoint < s.length() && s.charAt(insertionPoint) == '}';
                String inserted = expandBlock ? indentation + "    " + "\n" + indentation : indentation;
                if (inserted.isEmpty()) return;
                autoIndenting = true;
                programmaticEdit = true;
                try {
                    s.insert(insertionPoint, inserted);
                    int caret = insertionPoint + (expandBlock ? indentation.length() + 4 : indentation.length());
                    editor.input.setSelection(Math.min(caret, s.length()));
                } finally {
                    programmaticEdit = false;
                    autoIndenting = false;
                }
                updateStatus();
                scheduleEditorAssist();
            }
        });
        editor.setOnCursorChangedListener(() -> {
            if (!highlighting && !applyingCompletion && !programmaticEdit) {
                updateStatus();
                scheduleEditorAssist();
            }
        });
        editor.input.setOnKeyListener((view, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (completionPopup != null && completionPopup.isShowing()) {
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    moveCompletionSelection(1);
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    moveCompletionSelection(-1);
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_TAB) {
                    commitSelectedCompletion();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
                    dismissCompletions();
                    return true;
                }
            }
            if (keyCode == KeyEvent.KEYCODE_TAB) {
                insertTab();
                return true;
            }
            return false;
        });
        editor.input.setOnClickListener(v -> {
            updateStatus();
            scheduleEditorAssist();
        });
        root.addView(editor, new LinearLayout.LayoutParams(-1, 0, 1));


        statusLine = text("Ln 1  Col 1  INS  UTF-8", 10, statusTextColor, true);
        statusLine.setPadding(dp(9), dp(6), dp(9), dp(6));
        statusLine.setBackgroundColor(statusBackgroundColor);
        root.addView(statusLine);


        appContainer = new FrameLayout(this);
        appContainer.addView(root, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout splash = createStartupSplash();
        appContainer.addView(splash, new FrameLayout.LayoutParams(-1, -1));
        setContentView(appContainer);
        animateStartupSplash(splash);
    }

    private void insertTab() {
        if (editor == null) return;
        int selectionStart = editor.input.getSelectionStart();
        int selectionEnd = editor.input.getSelectionEnd();
        if (selectionStart < 0 || selectionEnd < 0) return;
        int start = Math.min(selectionStart, selectionEnd);
        int end = Math.max(selectionStart, selectionEnd);
        editor.input.getText().replace(start, end, "    ");
        editor.input.setSelection(start + 4);
        editor.input.requestFocus();
    }

    private FrameLayout createStartupSplash() {
        FrameLayout splash = new FrameLayout(this);
        GradientDrawable backdrop = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF050A18, 0xFF0B1F36, 0xFF071321});
        splash.setBackground(backdrop);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(24), dp(16), dp(24), dp(16));
        FrameLayout.LayoutParams contentParams =
                new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        splash.addView(content, contentParams);

        TextView eyebrow = text("KIX  /  PORTABLE DEVELOPMENT", 10, 0xFF8CA7BE, true);
        eyebrow.setGravity(Gravity.CENTER);
        eyebrow.setLetterSpacing(0.12f);
        content.addView(eyebrow, new LinearLayout.LayoutParams(-2, -2));

        TextView logo = text("KX", 32, 0xFF061522, true);
        logo.setGravity(Gravity.CENTER);
        GradientDrawable logoShape = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF9AF5C8, 0xFF27B9A8});
        logoShape.setCornerRadius(dp(20));
        logoShape.setStroke(dp(1), 0xFFBFFFF0);
        logo.setBackground(logoShape);
        LinearLayout.LayoutParams logoParams =
                new LinearLayout.LayoutParams(dp(86), dp(86));
        logoParams.topMargin = dp(25);
        logoParams.bottomMargin = dp(23);
        content.addView(logo, logoParams);

        TextView title = text("GAME BOY DEV", 23, 0xFFF2F8FF, true);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.08f);
        content.addView(title, new LinearLayout.LayoutParams(-2, -2));

        TextView byline = text("BY KHALIL XMODZ™", 12, 0xFF5DE0CE, true);
        byline.setGravity(Gravity.CENTER);
        byline.setLetterSpacing(0.10f);
        LinearLayout.LayoutParams bylineParams =
                new LinearLayout.LayoutParams(-2, -2);
        bylineParams.topMargin = dp(9);
        content.addView(byline, bylineParams);

        View accent = new View(this);
        GradientDrawable accentShape = new GradientDrawable();
        accentShape.setColor(0xFF2E8C87);
        accentShape.setCornerRadius(dp(2));
        accent.setBackground(accentShape);
        LinearLayout.LayoutParams accentParams =
                new LinearLayout.LayoutParams(dp(42), dp(3));
        accentParams.topMargin = dp(25);
        content.addView(accent, accentParams);

        ProgressBar progress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(0);
        progress.setProgressTintList(ColorStateList.valueOf(0xFF5DE0CE));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF20364A));
        progress.setTag("startup_progress");
        LinearLayout.LayoutParams progressParams =
                new LinearLayout.LayoutParams(dp(226), dp(5));
        progressParams.topMargin = dp(25);
        content.addView(progress, progressParams);

        LinearLayout loadingRow = new LinearLayout(this);
        loadingRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams loadingParams =
                new LinearLayout.LayoutParams(dp(226), -2);
        loadingParams.topMargin = dp(12);
        content.addView(loadingRow, loadingParams);

        TextView loadingLabel = text("INITIALIZING EDITOR", 9, 0xFF91A8BA, true);
        loadingLabel.setLetterSpacing(0.07f);
        loadingRow.addView(loadingLabel, new LinearLayout.LayoutParams(0, -2, 1));

        TextView percent = text("0%", 9, 0xFF5DE0CE, true);
        percent.setTag("startup_percent");
        loadingRow.addView(percent);

        TextView footer = text("C  /  GBDK  ·  NINTENDO GAME BOY", 9, 0xFF71899C, true);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams =
                new LinearLayout.LayoutParams(-2, -2);
        footerParams.topMargin = dp(36);
        content.addView(footer, footerParams);

        return splash;
    }

    private void animateStartupSplash(View splash) {
        ProgressBar progress = splash.findViewWithTag("startup_progress");
        TextView percent = splash.findViewWithTag("startup_percent");
        ValueAnimator loading = ValueAnimator.ofInt(0, 100);
        loading.setDuration(1500);
        loading.setInterpolator(new DecelerateInterpolator());
        loading.addUpdateListener(animation -> {
            int value = (Integer) animation.getAnimatedValue();
            progress.setProgress(value);
            percent.setText(value + "%");
        });
        loading.start();

        splash.postDelayed(() -> {
            AlphaAnimation fade = new AlphaAnimation(1f, 0f);
            fade.setDuration(320);
            fade.setFillAfter(true);
            splash.startAnimation(fade);
            splash.postDelayed(() -> {
                if (splash.getParent() instanceof FrameLayout) {
                    ((FrameLayout) splash.getParent()).removeView(splash);
                }
            }, 330);
        }, 1580);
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
                items = new String[]{"New C file...", "New header...", "Project files...", "Open...", "Save", "Save As...", "New Project...", "Examples"};
                break;
            case "Edit":
                items = new String[]{"Find...", "Go to line...", "Select All", "Autocomplete"};
                break;
            case "Search":
                items = new String[]{"Find...", "Go to line..."};
                break;
            case "Run":
                items = new String[]{"Build", "Build log...", "Run ROM / Inspect...", "Import ROM..."};
                break;
            case "Options":
                items = new String[]{"Font size", "Toggle line numbers", "Toggle word wrap", "Themes..."};
                break;
            default:
                items = new String[]{"Game Boy Development Guide", "C Language Guide", "GBDK API help", "Keyboard shortcuts", "About KIX Game Boy Studio"};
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
            case "New C file...": promptNewSourceFile(false); break;
            case "New header...": promptNewSourceFile(true); break;
            case "Project files...": showProjectFiles(); break;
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
            case "Build log...": showBuildLogDialog("Build details"); break;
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
            case "Game Boy Development Guide": showGuide(); break;
            case "C Language Guide": showCLanguageGuide(); break;
            case "GBDK API help": showApiHelp(); break;
            case "Keyboard shortcuts": showShortcuts(); break;
            case "About KIX Game Boy Studio": showAbout(); break;
        }
    }

    private void showThemeDialog() {
        String[] labels = {
                "Turbo C Classic", "Modern Dark", "Light Paper", "Game Boy Green",
                "Ocean Blue", "Midnight Purple", "Classic C64", "Classic DOS",
                "Amber Terminal", "Matrix Green", "Dracula", "Monokai", "Nord",
                "Solarized Dark", "Gruvbox", "Cyberpunk Neon", "Rose Night", "Slate",
                "Mint", "Sunset", "Ice Blue", "Paper & Ink", "Green Terminal",
                "Blueprint", "Retro Red", "Forest"
        };
        String[] ids = {
                "turbo", "dark", "light", "gameboy", "ocean", "purple",
                "classic-c64", "classic-dos", "amber", "matrix", "dracula", "monokai",
                "nord", "solarized", "gruvbox", "cyberpunk", "rose", "slate",
                "mint", "sunset", "ice", "paper", "terminal", "blueprint",
                "retro-red", "forest"
        };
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

    private void newFile() { promptNewSourceFile(false); }

    private void promptNewSourceFile(boolean header) {
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint(header ? "player.h" : "player.c");
        name.setText(header ? "player.h" : "player.c");
        new AlertDialog.Builder(this).setTitle(header ? "New C header" : "New C source file")
                .setView(name).setNegativeButton("CANCEL", null)
                .setPositiveButton("CREATE", (d, w) -> createSourceFile(name.getText().toString(), header)).show();
    }

    private void createSourceFile(String rawName, boolean header) {
        String name = rawName == null ? "" : rawName.trim().replaceAll("[^A-Za-z0-9_.-]", "_");
        if (name.isEmpty()) name = header ? "module.h" : "module.c";
        if (!name.contains(".")) name += header ? ".h" : ".c";
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        if (!(lower.endsWith(".c") || lower.endsWith(".h"))) {
            Toast.makeText(this, "Use a .c or .h filename", Toast.LENGTH_LONG).show();
            return;
        }
        if (projectDirectory == null) initializeWorkspace();
        File file = new File(projectDirectory, name);
        if (file.exists()) {
            Toast.makeText(this, "A file with this name already exists", Toast.LENGTH_LONG).show();
            return;
        }
        String content;
        if (lower.endsWith(".h")) {
            String guard = name.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]", "_") + "_";
            content = "#ifndef " + guard + "\n#define " + guard + "\n\n#endif\n";
        } else {
            String symbol = name.substring(0, name.length() - 2).replaceAll("[^A-Za-z0-9_]", "_");
            if (symbol.isEmpty()) symbol = "module";
            content = "void " + symbol + "_update(void)\n{\n}\n";
        }
        try {
            writeText(file, content);
            switchProjectFile(file);
            Toast.makeText(this, "Created " + name, Toast.LENGTH_SHORT).show();
        } catch (Exception error) {
            Toast.makeText(this, "Could not create file: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private File[] getProjectFiles() {
        if (projectDirectory == null || !projectDirectory.isDirectory()) return new File[0];
        File[] files = projectDirectory.listFiles(file -> file.isFile()
                && (file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".c")
                || file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".h")));
        if (files == null) return new File[0];
        java.util.Arrays.sort(files, (left, right) -> left.getName().compareToIgnoreCase(right.getName()));
        return files;
    }

    private void showProjectFiles() {
        saveCurrent();
        File[] files = getProjectFiles();
        String[] labels = new String[files.length];
        for (int i = 0; i < files.length; i++)
            labels[i] = (currentFile != null && files[i].equals(currentFile) ? "●  " : "    ") + files[i].getName();
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Project files · " + (projectDirectory == null ? "Project" : projectDirectory.getName()))
                .setItems(labels, (d, which) -> switchProjectFile(files[which]))
                .setNegativeButton("CLOSE", null)
                .setNeutralButton("NEW C", (d, w) -> promptNewSourceFile(false))
                .setPositiveButton("NEW H", (d, w) -> promptNewSourceFile(true)).create();
        dialog.show();
    }

    private void switchProjectFile(File file) {
        if (file == null || !file.isFile()) return;
        if (currentUri == null && currentFile != null && currentFile.equals(file)) return;
        if (currentUri != null || currentFile != null) saveCurrent();
        try {
            currentUri = null;
            currentFile = file;
            currentName = file.getName();
            setEditorText(readLocalText(file));
            updateFileTitle();
            editor.input.requestFocus();
            printOutput("Opened project file: " + currentName + "\n");
        } catch (Exception error) {
            Toast.makeText(this, "Could not open file: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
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
                if (currentFile == null) currentFile = new File(projectDirectory, "main.c");
                File parent = currentFile.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs())
                    throw new IllegalStateException("Could not create project folder");
                try (FileOutputStream stream = new FileOutputStream(currentFile)) {
                    stream.write(source.getBytes(StandardCharsets.UTF_8));
                    stream.flush();
                }
                if (projectDirectory != null && currentFile.getParentFile() != null
                        && currentFile.getParentFile().equals(projectDirectory)) {
                    prefs.edit().putString("project_dir", projectDirectory.getAbsolutePath())
                            .putString("active_file", currentFile.getAbsolutePath()).apply();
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
                setEditorText(new String(bytes, StandardCharsets.UTF_8));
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
        saveCurrent();
        String name = rawName.trim().replaceAll("[^A-Za-z0-9_-]", "");
        if (name.isEmpty()) name = "HelloGameBoy";
        File folder = new File(getFilesDir(), "projects/" + name);
        if (!folder.exists() && !folder.mkdirs()) {
            Toast.makeText(this, "Could not create project folder", Toast.LENGTH_LONG).show();
            return;
        }
        projectDirectory = folder;
        currentFile = new File(folder, "main.c");
        currentUri = null;
        currentName = "main.c";
        try {
            writeText(currentFile, defaultSource());
            writeText(new File(folder, "Makefile"), makefileSource());
            writeText(new File(folder, "README.txt"),
                    "KIX Game Boy Studio project\nTarget: original Game Boy DMG\nCompiler: bundled legacy GBDK GBZ80 toolchain\nBuild in KIX Game Boy Studio.\n");
            prefs.edit().putString("project_dir", folder.getAbsolutePath())
                    .putString("active_file", currentFile.getAbsolutePath()).apply();
            setEditorText(readLocalText(currentFile));
        } catch (Exception error) {
            Toast.makeText(this, "Project setup failed: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
        updateFileTitle();
        renderFileTabs();
        printOutput("Project created: " + folder.getName() + "\n");
    }

    private void showExamples() {
        try {
            String[] files = getAssets().list("examples");
            if (files == null || files.length == 0) {
                Toast.makeText(this, "No examples found", Toast.LENGTH_SHORT).show();
                return;
            }
            java.util.Arrays.sort(files);
            ArrayList<String> labels = new ArrayList<>();
            ArrayList<String> sourceFiles = new ArrayList<>();
            for (String file : files) {
                if (!file.toLowerCase(java.util.Locale.ROOT).endsWith(".c")) continue;
                sourceFiles.add(file);
                labels.add(exampleTitle(file));
            }
            if (sourceFiles.isEmpty()) return;
            new AlertDialog.Builder(this).setTitle("Game Boy C examples (" + sourceFiles.size() + ")")
                    .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                        String fileName = sourceFiles.get(which);
                        try {
                            if (projectDirectory == null) initializeWorkspace();
                            File exampleFile = new File(projectDirectory, fileName);
                            writeText(exampleFile, readAssetText("examples/" + fileName));
                            switchProjectFile(exampleFile);
                            printOutput("Copied example into project: " + fileName + "\n");
                        } catch (Exception error) {
                            Toast.makeText(this, "Could not load example: " + error.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    }).show();
        } catch (Exception error) {
            Toast.makeText(this, "Examples could not be listed: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private String exampleTitle(String fileName) {
        String value = fileName.replace(".c", "").replace('_', ' ').replace('-', ' ');
        String[] words = value.split("\\s+");
        StringBuilder title = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            if (title.length() > 0) title.append(' ');
            title.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return title.toString();
    }

    private String readAssetText(String path) throws Exception {
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(getAssets().open(path), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) content.append(line).append('\n');
        }
        return content.toString();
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
        updateAutoComplete(false);
    }

    private void updateAutoComplete(boolean force) {
        if (editor == null) return;
        String activeSource = editor.input.getText().toString();
        int cursor = editor.input.getSelectionStart();
        if (cursor < 0 || cursor > activeSource.length()
                || isInsideCommentOrString(activeSource, cursor)) {
            dismissCompletions();
            return;
        }
        int start = cursor;
        while (start > 0 && isIdentifierCharacter(activeSource.charAt(start - 1))) start--;
        String prefix = activeSource.substring(start, cursor);
        boolean memberAccess = start > 0 && (activeSource.charAt(start - 1) == '.'
                || (start > 1 && activeSource.charAt(start - 1) == '>'
                && activeSource.charAt(start - 2) == '-'));
        if (prefix.isEmpty() && !force && !memberAccess) {
            dismissCompletions();
            return;
        }
        String projectSource = collectProjectCompletionSource(activeSource);
        ArrayList<CompletionEntry> matches = memberAccess
                ? collectMemberCompletions(projectSource, activeSource, start, prefix)
                : new ArrayList<CompletionEntry>();
        if (!memberAccess || matches.isEmpty()) matches = collectCompletions(projectSource, prefix);
        if (matches.isEmpty()) {
            dismissCompletions();
            return;
        }
        currentSuggestions = matches;
        completionSelection = 0;
        renderCompletions();
    }

    private String collectProjectCompletionSource(String activeSource) {
        if (currentUri != null || projectDirectory == null) return activeSource;
        StringBuilder all = new StringBuilder();
        for (File file : getProjectFiles()) {
            if (currentFile != null && file.equals(currentFile)) continue;
            try { all.append(readLocalText(file)).append('\n'); } catch (Exception ignored) { }
        }
        all.append(activeSource);
        return all.toString();
    }

    private boolean isInsideCommentOrString(String source, int cursor) {
        boolean lineComment = false, blockComment = false, string = false, character = false, escaped = false;
        for (int i = 0; i < cursor; i++) {
            char c = source.charAt(i);
            char next = i + 1 < cursor ? source.charAt(i + 1) : '\0';
            if (lineComment) {
                if (c == '\n') lineComment = false;
                continue;
            }
            if (blockComment) {
                if (c == '*' && next == '/') { blockComment = false; i++; }
                continue;
            }
            if (string || character) {
                if (escaped) { escaped = false; continue; }
                if (c == '\\') { escaped = true; continue; }
                if (string && c == '"') string = false;
                else if (character && c == '\'') character = false;
                continue;
            }
            if (c == '/' && next == '/') { lineComment = true; i++; }
            else if (c == '/' && next == '*') { blockComment = true; i++; }
            else if (c == '"') string = true;
            else if (c == '\'') character = true;
        }
        return lineComment || blockComment || string || character;
    }

    private ArrayList<CompletionEntry> collectCompletions(String source, String prefix) {
        ArrayList<CompletionEntry> result = new ArrayList<>();
        String code = maskCommentsAndLiterals(source);
        addDeclaredSymbols(result, code, prefix);
        for (String[] item : BUILTIN_COMPLETIONS)
            addCompletion(result, item[0], item[1], item[2], prefix);
        java.util.regex.Matcher macroMatcher = Pattern.compile("(?m)^\\s*#\\s*define\\s+([A-Za-z_]\\w*)").matcher(code);
        while (macroMatcher.find())
            addCompletion(result, macroMatcher.group(1), "Macro", "Macro declared in the project", prefix);
        java.util.regex.Matcher enumMatcher = Pattern.compile("\\b([A-Z][A-Z0-9_]*)\\b(?=\\s*(?:=|,))").matcher(code);
        while (enumMatcher.find())
            addCompletion(result, enumMatcher.group(1), "Constant", "Enum or constant declared in the project", prefix);
        for (String[] item : CODE_SNIPPETS)
            addCompletion(result, item[0], item[1], item[2], prefix, item[3]);
        java.util.Collections.sort(result, (left, right) -> {
            int score = completionScore(left.name, prefix) - completionScore(right.name, prefix);
            return score != 0 ? score : left.name.compareToIgnoreCase(right.name);
        });
        return result;
    }

    private ArrayList<CompletionEntry> collectMemberCompletions(String projectSource,
            String activeSource, int prefixStart, String prefix) {
        ArrayList<CompletionEntry> result = new ArrayList<>();
        int operatorStart = prefixStart - 1;
        if (operatorStart > 0 && activeSource.charAt(operatorStart) == '>'
                && activeSource.charAt(operatorStart - 1) == '-') operatorStart--;
        int objectEnd = operatorStart;
        while (objectEnd > 0 && Character.isWhitespace(activeSource.charAt(objectEnd - 1))) objectEnd--;
        int objectStart = objectEnd;
        while (objectStart > 0 && isIdentifierCharacter(activeSource.charAt(objectStart - 1))) objectStart--;
        if (objectStart == objectEnd) return result;
        String objectName = activeSource.substring(objectStart, objectEnd);
        String code = maskCommentsAndLiterals(projectSource);
        Pattern declaration = Pattern.compile("\\b([A-Za-z_]\\w*)\\s*\\**\\s+"
                + Pattern.quote(objectName) + "\\b");
        java.util.regex.Matcher declarationMatcher = declaration.matcher(code);
        String typeName = null;
        while (declarationMatcher.find()) typeName = declarationMatcher.group(1);
        if (typeName == null) return result;

        String fields = null;
        Pattern namedStruct = Pattern.compile("\\bstruct\\s+" + Pattern.quote(typeName)
                + "\\s*\\{([\\s\\S]*?)\\}");
        java.util.regex.Matcher structMatcher = namedStruct.matcher(code);
        if (structMatcher.find()) fields = structMatcher.group(1);
        if (fields == null) {
            Pattern typedefStruct = Pattern.compile("typedef\\s+struct\\s*\\{([\\s\\S]*?)\\}\\s*"
                    + Pattern.quote(typeName) + "\\s*;");
            java.util.regex.Matcher typedefMatcher = typedefStruct.matcher(code);
            if (typedefMatcher.find()) fields = typedefMatcher.group(1);
        }
        if (fields == null) return result;

        Pattern fieldPattern = Pattern.compile("(?:UINT8|INT8|UINT16|INT16|BYTE|UBYTE|WORD|BOOLEAN|char|int|short|long|float|double|[A-Za-z_]\\w*)"
                + "\\s*\\**\\s*([A-Za-z_]\\w*)\\s*(?:\\[[^\\]]*\\])?\\s*[;,=]");
        java.util.regex.Matcher fieldMatcher = fieldPattern.matcher(fields);
        while (fieldMatcher.find())
            addCompletion(result, fieldMatcher.group(1), "Field", "Member of " + typeName, prefix);
        java.util.Collections.sort(result, (left, right) -> completionScore(left.name, prefix)
                - completionScore(right.name, prefix));
        return result;
    }

    private String maskCommentsAndLiterals(String source) {
        StringBuilder clean = new StringBuilder(source);
        boolean lineComment = false, blockComment = false, string = false, character = false, escaped = false;
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            char next = i + 1 < clean.length() ? clean.charAt(i + 1) : '\0';
            if (lineComment) {
                if (c == '\n') lineComment = false;
                else clean.setCharAt(i, ' ');
                continue;
            }
            if (blockComment) {
                if (c == '*' && next == '/') {
                    clean.setCharAt(i, ' ');
                    clean.setCharAt(i + 1, ' ');
                    i++;
                    blockComment = false;
                } else if (c != '\n') clean.setCharAt(i, ' ');
                continue;
            }
            if (string || character) {
                if (c != '\n') clean.setCharAt(i, ' ');
                if (escaped) { escaped = false; continue; }
                if (c == '\\') { escaped = true; continue; }
                if (string && c == '"') string = false;
                else if (character && c == 39) character = false;
                continue;
            }
            if (c == '/' && next == '/') {
                clean.setCharAt(i, ' ');
                clean.setCharAt(i + 1, ' ');
                i++;
                lineComment = true;
            } else if (c == '/' && next == '*') {
                clean.setCharAt(i, ' ');
                clean.setCharAt(i + 1, ' ');
                i++;
                blockComment = true;
            } else if (c == '"') {
                clean.setCharAt(i, ' ');
                string = true;
            } else if (c == 39) {
                clean.setCharAt(i, ' ');
                character = true;
            }
        }
        return clean.toString();
    }
    private boolean completionMatches(String candidate, String prefix) {
        if (prefix == null || prefix.isEmpty()) return true;
        String name = candidate.toLowerCase(java.util.Locale.ROOT);
        String query = prefix.toLowerCase(java.util.Locale.ROOT);
        if (name.startsWith(query) || name.contains(query)) return true;
        int matched = 0;
        for (int i = 0; i < name.length() && matched < query.length(); i++)
            if (name.charAt(i) == query.charAt(matched)) matched++;
        return matched == query.length();
    }

    private int completionScore(String candidate, String prefix) {
        if (prefix == null || prefix.isEmpty()) return 0;
        String name = candidate.toLowerCase(java.util.Locale.ROOT);
        String query = prefix.toLowerCase(java.util.Locale.ROOT);
        if (name.startsWith(query))
            return (candidate.startsWith(prefix) ? 0 : 8) + candidate.length() - prefix.length();
        int at = name.indexOf(query);
        if (at >= 0) return 100 + at * 3 + candidate.length();
        int matched = 0, gaps = 0, last = -1;
        for (int i = 0; i < name.length() && matched < query.length(); i++) {
            if (name.charAt(i) == query.charAt(matched)) {
                if (last >= 0) gaps += i - last - 1;
                last = i;
                matched++;
            }
        }
        return matched == query.length() ? 200 + gaps * 4 + candidate.length() : 10000;
    }

    private void addDeclaredSymbols(ArrayList<CompletionEntry> result, String source, String prefix) {
        String type = "(?:UINT8|INT8|UINT16|INT16|BYTE|UBYTE|WORD|BOOLEAN|char|int|short|long|float|double|void|struct\\s+[A-Za-z_]\\w*|[A-Za-z_]\\w*)";
        String modifiers = "(?:(?:static|const|volatile|unsigned|signed|inline|extern|register)\\s+)*";
        Pattern functions = Pattern.compile("\\b" + modifiers + type
                + "\\s+\\**\\s*([A-Za-z_]\\w*)\\s*\\(([^;{}]*)\\)\\s*(?:;|\\{)");
        java.util.regex.Matcher functionMatcher = functions.matcher(source);
        while (functionMatcher.find()) {
            String name = functionMatcher.group(1);
            if (!"if".equals(name) && !"while".equals(name) && !"for".equals(name) && !"switch".equals(name))
                addCompletion(result, name, "Function", "Function · " + functionMatcher.group(2).trim(), prefix);
        }

        Pattern variables = Pattern.compile("\\b" + modifiers + type
                + "\\s*\\**\\s*([A-Za-z_]\\w*)\\s*(?:\\[[^\\]]*\\])?\\s*(?==|;|,|\\))");
        java.util.regex.Matcher variableMatcher = variables.matcher(source);
        while (variableMatcher.find())
            addCompletion(result, variableMatcher.group(1), "Variable", "Variable declared in project files", prefix);

        Pattern typedefs = Pattern.compile("\\btypedef\\s+(?:struct\\s+)?[A-Za-z_]\\w*(?:\\s*\\*)?\\s+([A-Za-z_]\\w*)\\s*;");
        java.util.regex.Matcher typedefMatcher = typedefs.matcher(source);
        while (typedefMatcher.find())
            addCompletion(result, typedefMatcher.group(1), "Type", "Typedef declared in project files", prefix);

        Pattern structs = Pattern.compile("\\bstruct\\s+([A-Za-z_]\\w*)\\s*\\{([^}]*)\\}");
        java.util.regex.Matcher structMatcher = structs.matcher(source);
        while (structMatcher.find()) {
            Pattern fields = Pattern.compile("(?:UINT8|INT8|UINT16|INT16|BYTE|UBYTE|WORD|BOOLEAN|char|int|short|long|float|double|struct\\s+[A-Za-z_]\\w*|[A-Za-z_]\\w*)\\s*\\**\\s*([A-Za-z_]\\w*)");
            java.util.regex.Matcher fieldMatcher = fields.matcher(structMatcher.group(2));
            while (fieldMatcher.find())
                addCompletion(result, fieldMatcher.group(1), "Field", "Field in struct " + structMatcher.group(1), prefix);
        }

        Pattern enums = Pattern.compile("\\benum(?:\\s+[A-Za-z_]\\w*)?\\s*\\{([^}]*)\\}");
        java.util.regex.Matcher enumMatcher = enums.matcher(source);
        while (enumMatcher.find()) {
            java.util.regex.Matcher constants = Pattern.compile("\\b([A-Za-z_]\\w*)\\s*(?:=|,|$)").matcher(enumMatcher.group(1));
            while (constants.find())
                addCompletion(result, constants.group(1), "Enum", "Enumeration member", prefix);
        }
    }

    private void addCompletion(ArrayList<CompletionEntry> result, String name, String kind,
                               String description, String prefix) {
        addCompletion(result, name, kind, description, prefix, null);
    }

    private void addCompletion(ArrayList<CompletionEntry> result, String name, String kind,
                               String description, String prefix, String snippet) {
        if (name == null || name.isEmpty() || !completionMatches(name, prefix)) return;
        if (name.equalsIgnoreCase(prefix)) return;
        for (CompletionEntry existing : result)
            if (existing.name.equalsIgnoreCase(name)) return;
        result.add(new CompletionEntry(name, kind, description, snippet));
    }

    private void ensureCompletionPopup() {
        if (completionPopup != null) return;
        completionList = new LinearLayout(this);
        completionList.setOrientation(LinearLayout.VERTICAL);
        completionList.setPadding(dp(2), dp(2), dp(2), dp(2));
        completionList.setBackgroundColor(completionBackgroundColor);
        completionPopup = new PopupWindow(completionList, dp(300), dp(240), false);
        completionPopup.setBackgroundDrawable(new ColorDrawable(completionBackgroundColor));
        completionPopup.setFocusable(false);
        completionPopup.setTouchable(true);
        completionPopup.setOutsideTouchable(false);
        completionPopup.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        completionPopup.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        completionPopup.setElevation(dp(8));
    }

    private void renderCompletions() {
        if (currentSuggestions.isEmpty() || editor == null) { dismissCompletions(); return; }
        ensureCompletionPopup();
        completionList.removeAllViews();
        int count = Math.min(7, currentSuggestions.size());
        for (int i = 0; i < count; i++) {
            final int index = i;
            CompletionEntry entry = currentSuggestions.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(5), 0, dp(5), 0);
            row.setBackgroundColor(i == completionSelection ? 0xFF42536F : completionBackgroundColor);

            TextView kind = text(entry.kind.toUpperCase(java.util.Locale.ROOT), 8,
                    i == completionSelection ? 0xFFFFFFFF : cyan, true);
            kind.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(kind, new LinearLayout.LayoutParams(dp(52), -1));

            TextView name = text(entry.name, 11, i == completionSelection ? 0xFFFFFFFF : yellow, true);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(name, new LinearLayout.LayoutParams(0, -1, 1));

            TextView detail = text(entry.description, 7, i == completionSelection ? 0xFFE2E8F0 : hintColor, false);
            detail.setSingleLine(true);
            detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
            detail.setMaxWidth(dp(78));
            detail.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            row.addView(detail, new LinearLayout.LayoutParams(-2, -1));

            completionList.addView(row, new LinearLayout.LayoutParams(-1, dp(29)));
            row.setOnClickListener(v -> insertAutoComplete(currentSuggestions.get(index)));
        }

        int height = dp(count * 29 + 4);
        int popupWidth = Math.max(dp(180), Math.min(dp(292),
                getResources().getDisplayMetrics().widthPixels - dp(24)));
        int cursor = Math.max(0, Math.min(editor.input.getSelectionStart(), editor.input.length()));
        android.text.Layout layout = editor.input.getLayout();
        int xOffset = dp(4), yOffset = -editor.input.getHeight() + dp(4);
        if (layout != null) {
            int line = layout.getLineForOffset(cursor);
            xOffset += editor.input.getPaddingLeft()
                    + (int) layout.getPrimaryHorizontal(cursor) - editor.input.getScrollX();
            yOffset += editor.input.getPaddingTop()
                    + layout.getLineBottom(line) - editor.input.getScrollY();
        }
        final int popupXOffset = xOffset;
        final int popupYOffset = yOffset;
        if (completionPopup.isShowing()) {
            completionPopup.update(editor.input, popupXOffset, popupYOffset, popupWidth, height);
        } else {
            completionPopup.setWidth(popupWidth);
            completionPopup.setHeight(height);
            editor.input.post(() -> {
                if (completionPopup != null && !completionPopup.isShowing()
                        && editor != null && editor.input.hasFocus()) {
                    completionPopup.showAsDropDown(editor.input, popupXOffset, popupYOffset, Gravity.START);
                }
            });
        }
    }

    private void moveCompletionSelection(int direction) {
        if (currentSuggestions.isEmpty()) return;
        int max = Math.min(9, currentSuggestions.size()) - 1;
        completionSelection = Math.max(0, Math.min(max, completionSelection + direction));
        renderCompletions();
    }

    private void commitSelectedCompletion() {
        if (currentSuggestions.isEmpty()) { dismissCompletions(); return; }
        int index = Math.max(0, Math.min(completionSelection, currentSuggestions.size() - 1));
        insertAutoComplete(currentSuggestions.get(index));
    }

    private void dismissCompletions() {
        if (completionPopup != null && completionPopup.isShowing()) completionPopup.dismiss();
    }

    private void insertAutoComplete(CompletionEntry completion) {
        if (editor == null || completion == null) return;
        android.text.Editable editable = editor.input.getText();
        int cursor = editor.input.getSelectionStart();
        if (cursor < 0) cursor = editable.length();
        cursor = Math.min(cursor, editable.length());
        int start = cursor;
        while (start > 0 && isIdentifierCharacter(editable.charAt(start - 1))) start--;

        applyingCompletion = true;
        try {
            if (completion.insertText != null) {
                editable.replace(start, cursor, completion.insertText);
                int target = start + Math.max(0, completion.cursorOffset);
                editor.input.setSelection(Math.min(target, editable.length()));
            } else {
                editable.replace(start, cursor, completion.name);
                int newCursor = start + completion.name.length();
                if ("Function".equals(completion.kind)
                        && (newCursor >= editable.length() || editable.charAt(newCursor) != '(')) {
                    editable.insert(newCursor, "()");
                    newCursor++;
                }
                editor.input.setSelection(Math.min(newCursor, editable.length()));
            }
        } finally {
            applyingCompletion = false;
        }
        dismissCompletions();
        editor.input.requestFocus();
        updateStatus();
    }

    private void showAutocomplete() {
        updateAutoComplete(true);
        if (completionPopup == null || !completionPopup.isShowing())
            Toast.makeText(this, "Type a name or select a symbol to see suggestions", Toast.LENGTH_SHORT).show();
    }

    private void showFontDialog() {
        String[] sizes = {"12", "13", "14", "15", "16", "18", "20"};
        new AlertDialog.Builder(this).setTitle("Editor font size").setItems(sizes, (d, which) -> {
            fontSize = Float.parseFloat(sizes[which]);
            prefs.edit().putFloat("font_size", fontSize).apply();
            editor.setFontSize(fontSize);
        }).show();
    }

    private void showCLanguageGuide() {
        try {
            TextView content = text(readAssetText("guide/c_language_guide.txt"), 13, white, false);
            content.setTypeface(Typeface.MONOSPACE);
            content.setTextIsSelectable(true);
            content.setLineSpacing(dp(4), 1.0f);
            content.setPadding(dp(12), dp(12), dp(12), dp(12));
            ScrollView scroll = new ScrollView(this);
            scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle("C Language Guide · Input / Output")
                    .setView(scroll)
                    .setPositiveButton("CLOSE", null)
                    .create();
            dialog.show();
            if (dialog.getWindow() != null) {
                int height = (int) (getResources().getDisplayMetrics().heightPixels * 0.84f);
                dialog.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, height);
            }
        } catch (Exception error) {
            Toast.makeText(this, "C guide could not be opened: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showGuide() {
        try {
            TextView content = text(readAssetText("guide/gameboy_guide.txt"), 13, white, false);
            content.setTypeface(Typeface.MONOSPACE);
            content.setTextIsSelectable(true);
            content.setLineSpacing(dp(4), 1.0f);
            content.setPadding(dp(12), dp(12), dp(12), dp(12));
            ScrollView scroll = new ScrollView(this);
            scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle("Game Boy Development Guide")
                    .setView(scroll)
                    .setPositiveButton("CLOSE", null)
                    .create();
            dialog.show();
            if (dialog.getWindow() != null) {
                int height = (int) (getResources().getDisplayMetrics().heightPixels * 0.82f);
                dialog.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, height);
            }
        } catch (Exception error) {
            Toast.makeText(this, "Guide could not be opened: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showBuildLogDialog(String title) {
        String details = buildMessages.length() == 0 ? "No build messages are available." : buildMessages.toString();
        TextView content = text(details, 12, white, false);
        content.setTypeface(Typeface.MONOSPACE);
        content.setTextIsSelectable(true);
        content.setPadding(dp(12), dp(12), dp(12), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setView(scroll)
                .setPositiveButton("CLOSE", null)
                .setNeutralButton("COPY", (d, which) -> {
                    android.content.ClipboardManager clipboard =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("KIX build log", details));
                        Toast.makeText(this, "Build log copied", Toast.LENGTH_SHORT).show();
                    }
                }).create();
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.72f));
    }

    private void showApiHelp() {
        new AlertDialog.Builder(this)
                .setTitle("GBDK quick reference")
                .setMessage("Common headers:\n#include <gb/gb.h>\n#include <gb/cgb.h>\n\nDisplay:\nDISPLAY_ON;\nSHOW_BKG;\nSHOW_SPRITES;\nwait_vbl_done();\n\nInput:\njoypad();\nJ_A, J_B, J_START, J_SELECT\n\nGraphics:\nset_bkg_data()\nset_bkg_tiles()\nset_sprite_data()\nset_sprite_tile()\nmove_sprite()\n\nFull API documentation: gbdk.org")
                .setPositiveButton("OK", null).show();
    }

    private void showShortcuts() {
        new AlertDialog.Builder(this).setTitle("Keyboard shortcuts")
                .setMessage("Ctrl + N  New source\nCtrl + O  Open source\nCtrl + S  Save\nCtrl + F  Find\nCtrl + B  Build\nF1  Help\nF2  Save\nF3  Open\nF9  Build\nF10  Run / ROM inspector\nTab  Insert four spaces\nBraces / brackets / quotes  Auto-pair\nEnter after {  Create an indented block")
                .setPositiveButton("OK", null).show();
    }

    private void showAbout() {
        new AlertDialog.Builder(this).setTitle("KIX Game Boy Studio")
                .setMessage("Version 1.9.0\nMade by khalilxmodz™\n\nPortrait Android C IDE with a Turbo C-style editor.\n\nFeatures: contextual IntelliSense, keyboard input stability, project-wide source file tabs, Game Boy and C language guides, a multi-file C example library, 26 selectable themes, compact code completion and the KIX Sky Raid airplane-combat game example.\n\nCompiler: GBDK Emscripten 1.0.2 (legacy GBZ80 target), running as WebAssembly in Android WebView. This is not current GBDK-2020 4.x.\n\nEmulator: Peanut-GB, original DMG mode. MiniGB APU stereo sound supports all four original DMG sound channels. Game Boy Color is not included.")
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
                Toast.makeText(MainActivity.this, "Build failed", Toast.LENGTH_LONG).show();
                showBuildLogDialog("Build failed");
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
        Map<String, String> projectSources;
        try { projectSources = collectProjectBuildFiles(); }
        catch (Exception error) {
            Toast.makeText(this, "Could not read project files: " + error.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        boolean hasCSource = false;
        for (String filename : projectSources.keySet())
            if (filename.toLowerCase(java.util.Locale.ROOT).endsWith(".c")) hasCSource = true;
        if (!hasCSource) {
            Toast.makeText(this, "Add at least one .c source file before building", Toast.LENGTH_LONG).show();
            return;
        }
        buildInProgress = true;
        buildMessages.setLength(0);
        printOutput("\n[BUILD] Compiling " + projectSources.size() + " project files for Nintendo Game Boy...\n");
        compiler.compile(projectSources);
    }

    private Map<String, String> collectProjectBuildFiles() throws Exception {
        Map<String, String> files = new LinkedHashMap<>();
        if (currentUri != null || projectDirectory == null) {
            files.put(safeProjectFilename(currentName), editor.input.getText().toString());
            return files;
        }
        for (File file : getProjectFiles())
            files.put(file.getName(), file.equals(currentFile) ? editor.input.getText().toString() : readLocalText(file));
        if (currentFile != null && !files.containsKey(currentFile.getName())
                && (currentFile.getName().endsWith(".c") || currentFile.getName().endsWith(".h")))
            files.put(currentFile.getName(), editor.input.getText().toString());
        return files;
    }

    private String safeProjectFilename(String value) {
        String name = value == null ? "main.c" : new File(value).getName();
        name = name.replaceAll("[^A-Za-z0-9_.-]", "_");
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        if (!lower.endsWith(".c") && !lower.endsWith(".h")) name = "main.c";
        return name;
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

        android.text.Editable editable = editor.input.getText();
        if (editable == null) return;

        String source = editable.toString();
        highlighting = true;
        try {
            // Re-style the existing Editable instead of calling EditText.setText().
            // Replacing the whole text resets Android's input connection and can switch
            // Gboard from its numeric/symbol page back to the alphabet page after each key.
            android.text.style.ForegroundColorSpan[] oldSpans =
                    editable.getSpans(0, editable.length(),
                            android.text.style.ForegroundColorSpan.class);
            for (android.text.style.ForegroundColorSpan span : oldSpans) {
                editable.removeSpan(span);
            }

            if (!source.isEmpty()) {
                paintMatches(editable, source,
                        Pattern.compile("//[^\\n]*|/\\*[\\s\\S]*?\\*/"), 0xFF72A36D);
                paintMatches(editable, source,
                        Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'"), 0xFFD7BA7D);
                paintMatches(editable, source,
                        Pattern.compile("#\\s*\\w+"), 0xFF80D8FF);
                paintMatches(editable, source,
                        Pattern.compile("\\b(typedef|struct|enum|const|volatile|static|extern|unsigned|signed|void|char|short|int|long|float|double|return|if|else|for|while|do|switch|case|break|continue|sizeof)\\b"),
                        0xFF55DDEE);
                paintMatches(editable, source,
                        Pattern.compile("\\b(DISPLAY_ON|DISPLAY_OFF|SHOW_BKG|SHOW_SPRITES|wait_vbl_done|joypad|set_bkg_data|set_bkg_tiles|set_sprite_data|set_sprite_tile|move_sprite)\\b"),
                        0xFFFFD166);
                paintMatches(editable, source,
                        Pattern.compile("\\b[0-9]+\\b"), 0xFFC792EA);
            }
        } finally {
            highlighting = false;
        }
    }

    private void paintMatches(android.text.Editable text, String source, Pattern pattern, int color) {
        Matcher matcher = pattern.matcher(source);
        while (matcher.find()) {
            text.setSpan(new android.text.style.ForegroundColorSpan(color),
                    matcher.start(), matcher.end(),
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
        editor.setCurrentLine(line);
    }

    private void updateFileTitle() {
        if (fileTitle != null) fileTitle.setText(currentName);
        renderFileTabs();
    }

    private void renderFileTabs() {
        if (fileTabs == null) return;
        fileTabs.removeAllViews();
        for (File file : getProjectFiles()) {
            boolean active = currentUri == null && currentFile != null && currentFile.equals(file);
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.HORIZONTAL);
            tab.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable tabBackground = new GradientDrawable();
            tabBackground.setColor(active ? buttonColor : toolBarColor);
            tabBackground.setCornerRadius(dp(5));
            tabBackground.setStroke(dp(1), active ? cyan : buttonBorderColor);
            tab.setBackground(tabBackground);

            TextView name = text((active ? "● " : "") + file.getName(),
                    10, active ? yellow : white, active);
            name.setGravity(Gravity.CENTER);
            name.setPadding(dp(9), dp(5), dp(4), dp(5));
            tab.addView(name, new LinearLayout.LayoutParams(-2, dp(28)));
            name.setOnClickListener(v -> switchProjectFile(file));

            TextView delete = text("×", 16, 0xFFFF7777, true);
            delete.setGravity(Gravity.CENTER);
            delete.setPadding(dp(7), 0, dp(8), 0);
            delete.setContentDescription("Delete " + file.getName());
            tab.addView(delete, new LinearLayout.LayoutParams(-2, dp(28)));
            delete.setOnClickListener(v -> confirmDeleteProjectFile(file));

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(30));
            params.setMargins(dp(3), 0, dp(3), 0);
            fileTabs.addView(tab, params);
        }
    }

    private void confirmDeleteProjectFile(File file) {
        if (file == null || !file.isFile()) return;
        new AlertDialog.Builder(this)
                .setTitle("Delete project file?")
                .setMessage("Permanently delete " + file.getName() + " from this project?")
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("DELETE", (dialog, which) -> deleteProjectFile(file))
                .show();
    }

    private void deleteProjectFile(File file) {
        try {
            if (projectDirectory == null || file == null || !file.isFile()
                    || !file.getCanonicalFile().getParentFile().equals(projectDirectory.getCanonicalFile())) {
                Toast.makeText(this, "This file is not inside the current project", Toast.LENGTH_LONG).show();
                return;
            }

            boolean isCSource = file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".c");
            if (isCSource) {
                int sourceCount = 0;
                for (File item : getProjectFiles()) {
                    if (item.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".c")) sourceCount++;
                }
                if (sourceCount <= 1) {
                    Toast.makeText(this, "Keep at least one .c source file in the project", Toast.LENGTH_LONG).show();
                    return;
                }
            }

            boolean deletingCurrent = currentUri == null && currentFile != null
                    && currentFile.getCanonicalFile().equals(file.getCanonicalFile());
            if (!file.delete()) throw new IllegalStateException("Android could not delete the file");

            if (deletingCurrent) {
                currentFile = null;
                currentUri = null;
                File[] remaining = getProjectFiles();
                File next = null;
                for (File item : remaining) {
                    if ("main.c".equalsIgnoreCase(item.getName())) {
                        next = item;
                        break;
                    }
                }
                if (next == null && remaining.length > 0) next = remaining[0];
                if (next != null) {
                    switchProjectFile(next);
                } else {
                    currentName = "main.c";
                    currentFile = new File(projectDirectory, currentName);
                    setEditorText(defaultSource());
                    updateFileTitle();
                }
            }

            renderFileTabs();
            saveDraft();
            printOutput("[FILES] Deleted " + file.getName() + "\n");
            Toast.makeText(this, "Deleted " + file.getName(), Toast.LENGTH_SHORT).show();
        } catch (Exception error) {
            Toast.makeText(this, "Could not delete file: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void printOutput(String message) {
        if (message == null) return;
        buildMessages.append(message);
        if (buildMessages.length() > 24000) buildMessages.delete(0, buildMessages.length() - 18000);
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
                .putString("project_dir", projectDirectory == null ? "" : projectDirectory.getAbsolutePath())
                .putString("active_file", currentFile == null ? "" : currentFile.getAbsolutePath())
                .apply();
    }

    @Override
    protected void onPause() {
        saveDraft();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        dismissCompletions();
        if (editor != null && editorAssistRunnable != null)
            editor.input.removeCallbacks(editorAssistRunnable);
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
