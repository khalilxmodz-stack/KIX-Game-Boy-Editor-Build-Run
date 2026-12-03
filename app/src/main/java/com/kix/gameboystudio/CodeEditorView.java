package com.kix.gameboystudio;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class CodeEditorView extends LinearLayout {
    public final EditText input;
    private final TextView lineNumbers;

    public CodeEditorView(
            Context context,
            int background,
            int foreground,
            int accent,
            int gutterBackground,
            int hintColor) {
        super(context);
        setOrientation(HORIZONTAL);
        setBackgroundColor(background);

        lineNumbers = new TextView(context);
        lineNumbers.setGravity(Gravity.TOP | Gravity.RIGHT);
        lineNumbers.setTypeface(Typeface.MONOSPACE);
        lineNumbers.setTextSize(13);
        lineNumbers.setTextColor(accent);
        lineNumbers.setBackgroundColor(gutterBackground);
        lineNumbers.setPadding(dp(context, 8), dp(context, 13), dp(context, 8), dp(context, 8));
        lineNumbers.setText("1\n");
        addView(lineNumbers, new LayoutParams(dp(context, 42), LayoutParams.MATCH_PARENT));

        input = new EditText(context);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setTypeface(Typeface.MONOSPACE);
        input.setTextSize(14);
        input.setTextColor(foreground);
        input.setHintTextColor(hintColor);
        input.setHint("/* Start writing your Game Boy program... */");
        input.setBackgroundColor(background);
        input.setPadding(dp(context, 10), dp(context, 12), dp(context, 12), dp(context, 20));
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        input.setSingleLine(false);
        input.setHorizontallyScrolling(true);
        input.setTextIsSelectable(true);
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
    }

    public void setFontSize(float size) {
        input.setTextSize(size);
        lineNumbers.setTextSize(Math.max(10, size - 1));
        updateLineNumbers();
    }

    public void setLineNumbersVisible(boolean visible) {
        lineNumbers.setVisibility(visible ? VISIBLE : GONE);
    }

    private void updateLineNumbers() {
        int count = Math.max(1, input.getLineCount());
        StringBuilder numbers = new StringBuilder();
        for (int i = 1; i <= count; i++) numbers.append(i).append('\n');
        lineNumbers.setText(numbers.toString());
    }

    private static int dp(Context context, float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
