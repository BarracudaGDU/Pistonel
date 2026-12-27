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
        prefs(context).edit().putString(KEY, known(language)).apply();
    }

    /** "ro", "hu" or "en". */
    static String now(Context context) {
        return known(prefs(context).getString(KEY, Locale.getDefault().getLanguage()));
    }

    static String pick(Context context, String romanian, String hungarian, String english) {
        String language = now(context);
        return "hu".equals(language) ? hungarian : "en".equals(language) ? english : romanian;
    }

    private static String known(String language) {
        return "hu".equals(language) || "en".equals(language) ? language : "ro";
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
