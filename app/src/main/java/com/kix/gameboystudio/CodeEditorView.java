package com.kix.gameboystudio;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class CodeEditorView extends LinearLayout {
    public final EditText input;
    private final TextView lineNumbers;
    private final Context context;
    private final int accentColor;
    private final int normalLineColor;
    private int currentLine = 1;
    private float editorFontSize = 14f;
    private Runnable cursorChangedListener;

    private static class CursorAwareEditText extends EditText {
        private Runnable listener;
        CursorAwareEditText(Context context) { super(context); }
        void setCursorChangedListener(Runnable callback) { listener = callback; }
        @Override
        protected void onSelectionChanged(int selStart, int selEnd) {
            super.onSelectionChanged(selStart, selEnd);
            if (listener != null) listener.run();
        }
    }

    public CodeEditorView(Context context, int background, int foreground, int accent,
                          int gutterBackground, int hintColor) {
        super(context);
        this.context = context;
        this.accentColor = accent;
        this.normalLineColor = hintColor;
        setOrientation(HORIZONTAL);
        setBackgroundColor(background);

        lineNumbers = new TextView(context);
        lineNumbers.setGravity(Gravity.TOP | Gravity.RIGHT);
        lineNumbers.setTypeface(Typeface.MONOSPACE);
        lineNumbers.setTextSize(editorFontSize);
        lineNumbers.setTextColor(normalLineColor);
        lineNumbers.setBackgroundColor(gutterBackground);
        lineNumbers.setPadding(dp(context, 7), dp(context, 12), dp(context, 8), dp(context, 8));
        lineNumbers.setText("1");
        addView(lineNumbers, new LayoutParams(dp(context, 34), LayoutParams.MATCH_PARENT));

        CursorAwareEditText codeInput = new CursorAwareEditText(context);
        input = codeInput;
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setTypeface(Typeface.MONOSPACE);
        input.setTextSize(editorFontSize);
        input.setTextColor(foreground);
        input.setHintTextColor(hintColor);
        input.setHint("/* Start writing your Game Boy program... */");
        input.setBackgroundColor(background);
        input.setPadding(dp(context, 10), dp(context, 12), dp(context, 12), dp(context, 20));
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setTextDirection(View.TEXT_DIRECTION_LTR);
        input.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_NONE);
        input.setSingleLine(false);
        input.setHorizontallyScrolling(true);
        input.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        addView(input, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1));

        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateLineNumbers();
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        input.setOnScrollChangeListener((view, scrollX, scrollY, oldScrollX, oldScrollY) -> {
            lineNumbers.scrollTo(0, scrollY);
        });
        codeInput.setCursorChangedListener(() -> {
            if (cursorChangedListener != null) cursorChangedListener.run();
        });
        updateLineNumbers();
    }

    public void setOnCursorChangedListener(Runnable listener) {
        cursorChangedListener = listener;
    }

    public void setFontSize(float size) {
        editorFontSize = size;
        input.setTextSize(size);
        lineNumbers.setTextSize(size);
        updateLineNumbers();
    }

    public void setCurrentLine(int line) {
        int safeLine = Math.max(1, line);
        if (currentLine != safeLine) {
            currentLine = safeLine;
            updateLineNumbers();
        }
    }

    public void setLineNumbersVisible(boolean visible) {
        lineNumbers.setVisibility(visible ? VISIBLE : GONE);
    }

    private void updateLineNumbers() {
        int count = Math.max(1, input.getLineCount());
        int digits = Math.max(2, String.valueOf(count).length());
        LayoutParams params = (LayoutParams) lineNumbers.getLayoutParams();
        int desiredWidth = dp(context, 18 + digits * 10);
        if (params.width != desiredWidth) {
            params.width = desiredWidth;
            lineNumbers.setLayoutParams(params);
        }

        StringBuilder numbers = new StringBuilder();
        int activeStart = -1, activeEnd = -1;
        for (int i = 1; i <= count; i++) {
            if (i == currentLine) activeStart = numbers.length();
            String value = String.valueOf(i);
            for (int pad = value.length(); pad < digits; pad++) numbers.append(' ');
            numbers.append(value);
            if (i == currentLine) activeEnd = numbers.length();
            if (i < count) numbers.append('\n');
        }

        SpannableString styled = new SpannableString(numbers.toString());
        if (activeStart >= 0 && activeEnd > activeStart) {
            styled.setSpan(new ForegroundColorSpan(accentColor), activeStart, activeEnd,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            styled.setSpan(new BackgroundColorSpan(0x3340A0FF), activeStart, activeEnd,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            styled.setSpan(new StyleSpan(Typeface.BOLD), activeStart, activeEnd,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        lineNumbers.setText(styled);
    }

    private static int dp(Context context, float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
