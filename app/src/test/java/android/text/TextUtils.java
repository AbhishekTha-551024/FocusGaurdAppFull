package android.text;

/**
 * Test-only stand-in for Android TextUtils.isEmpty in the unit-test source set so Firebase SDK
 * exceptions whose constructors call GMS Preconditions.checkNotEmpty can be instantiated on JVM.
 */
public final class TextUtils {

    private TextUtils() {}

    public static boolean isEmpty(CharSequence str) {
        return str == null || str.length() == 0;
    }
}
