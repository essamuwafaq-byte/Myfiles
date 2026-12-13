package me.aap.fermata.ui.fragment;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

/** Car Player "Cinema" look: colours and the few building blocks the Home and Menu screens share. */
final class CinemaUi {
	static final int BG = 0xFF111014;
	static final int PANEL = 0xFF18161C;
	static final int CARD = 0xFF221F27;
	static final int TEXT = 0xFFF7F3EE;
	static final int MUTED = 0xFFA69EA6;
	static final int ACCENT = 0xFFFF7A45;
	static final int ON_ACCENT = 0xFF111014;
	static final int WARM = 0xFF3A1E14;

	private CinemaUi() {}

	static int dp(Context c, float v) {
		return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
	}

	static GradientDrawable round(Context c, int color, float radiusDp) {
		GradientDrawable d = new GradientDrawable();
		d.setColor(color);
		d.setCornerRadius(dp(c, radiusDp));
		return d;
	}

	/** Rounded, clickable, focusable surface with a ripple. */
	static void tappable(View v, int color, float radiusDp, View.OnClickListener click) {
		Context c = v.getContext();
		v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), round(c, color, radiusDp), null));
		v.setClickable(true);
		v.setFocusable(true);
		v.setOnClickListener(click);
	}

	static TextView text(Context c, CharSequence s, float sp, int color, boolean bold) {
		TextView t = new TextView(c);
		t.setText(s);
		t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
		t.setTextColor(color);
		t.setSingleLine(true);
		t.setEllipsize(TextUtils.TruncateAt.END);
		if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
		return t;
	}

	/** Square icon on a tinted rounded background. */
	static View icon(Context c, @DrawableRes int icon, int bg, int tint, int sizeDp) {
		FrameLayout f = new FrameLayout(c);
		f.setBackground(round(c, bg, sizeDp * 0.28f));
		ImageView i = new ImageView(c);
		i.setImageResource(icon);
		i.setImageTintList(ColorStateList.valueOf(tint));
		int is = dp(c, sizeDp * 0.55f);
		f.addView(i, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
		f.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
		return f;
	}

	/** Letters in a coloured square, standing in for a channel logo. */
	static View badge(Context c, String name, int bg, int sizeDp) {
		TextView t = text(c, initials(name), sizeDp * 0.3f, ON_ACCENT, true);
		t.setGravity(Gravity.CENTER);
		t.setBackground(round(c, bg, sizeDp * 0.28f));
		t.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
		return t;
	}

	static String initials(@Nullable String name) {
		if (name == null) return "";
		String s = name.trim();
		if (s.isEmpty()) return "";
		StringBuilder b = new StringBuilder(2);
		for (String w : s.split("\\s+")) {
			if (w.isEmpty()) continue;
			b.appendCodePoint(Character.toUpperCase(w.codePointAt(0)));
			if (b.length() >= 2) break;
		}
		if (b.length() == 1 && s.length() > 1) b.appendCodePoint(Character.toUpperCase(s.codePointAt(s.offsetByCodePoints(0, 1))));
		return b.toString();
	}

	static LinearLayout.LayoutParams weight(float w, boolean horizontal) {
		return horizontal ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w)
				: new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, w);
	}

	static final int[] TINTS = {0xFFFF7A45, 0xFFFFC857, 0xFF7BD389, 0xFF7FB7FF, 0xFFC79BFF};
}
