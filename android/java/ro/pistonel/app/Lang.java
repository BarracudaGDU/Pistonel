package ro.pistonel.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/** The language picked in the page, for what the phone itself shows: notifications and short messages. */
final class Lang {
    private static final String FILE = "limba";
    private static final String KEY = "limba";

    private Lang() {}

    static void set(Context context, String language) {
        prefs(context).edit().putString(KEY, "hu".equals(language) ? "hu" : "ro").apply();
    }

    static boolean hungarian(Context context) {
        return "hu".equals(prefs(context).getString(KEY, Locale.getDefault().getLanguage()));
    }

    static String pick(Context context, String romanian, String hungarian) {
        return hungarian(context) ? hungarian : romanian;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
