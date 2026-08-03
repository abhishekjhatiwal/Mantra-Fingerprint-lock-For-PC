package pclock;

/**
 * IMPORTANT: The RD Service capture (see RDServiceClient) hands back a PID
 * XML block that's designed to be verified server-side against UIDAI --
 * it is NOT a plain fingerprint template you can diff yourself.
 *
 * To do genuine 1:1 local matching (this capture vs. the enrolled capture)
 * you need Mantra's separate matching capability. Ask Mantra support for:
 *   "MFS100/MFS110 Client SDK" or "Biometric Matching SDK"
 * (different download than the RD Service you already installed). Some
 * versions ship a native DLL with a Match(template1, template2) style
 * export, which you'd call from Java via JNA.
 *
 * Until you confirm that, this interface keeps the rest of the app
 * (enrollment storage, lock overlay, tray control) fully working, with
 * matching swapped in as a single implementation.
 */
public interface FingerprintMatcher {

    /**
     * @param enrolledPidXml the PID XML captured once during enrollment
     * @param attemptPidXml  the PID XML captured at unlock time
     * @return true if same finger, false otherwise
     */
    boolean matches(String enrolledPidXml, String attemptPidXml);

    /**
     * Placeholder implementation. DO NOT use as-is for real security --
     * it always returns false until you wire in Mantra's real matcher.
     * Replace with a class that calls their native matching DLL via JNA,
     * e.g.:
     *
     *   public class MantraNativeMatcher implements FingerprintMatcher {
     *       interface MantraMatchLib extends Library {
     *           MantraMatchLib INSTANCE = Native.load("MantraMatch", MantraMatchLib.class);
     *           int Match(byte[] tmpl1, byte[] tmpl2, IntByReference score);
     *       }
     *       public boolean matches(String a, String b) {
     *           // extract raw templates from PID XML, call Match(), threshold the score
     *       }
     *   }
     */
    class NotWiredUpPlaceholder implements FingerprintMatcher {
        @Override
        public boolean matches(String enrolledPidXml, String attemptPidXml) {
            System.err.println("[FingerprintMatcher] No real matcher wired up yet. "
                    + "Enrollment/attempt capture succeeded, but matching always fails "
                    + "until you plug in Mantra's matching SDK.");
            return false;
        }
    }
}
