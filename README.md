# PC Fingerprint Lock (MFS110 / RD Service)

A system-tray Java app that shows a full-screen "locked" overlay and unlocks
when your enrolled fingerprint is presented on the Mantra MFS110.

## Requirements
- Java 17+ (JDK, not just JRE)
- Maven
- Mantra MFS110 RD Service already installed and running (you've already
  done this) — confirm it's listed and started in `services.msc`.

## Build & run
```
mvn clean package
java -jar target/pc-fingerprint-lock-1.0.0.jar
```

## What works right now
- Finds the local RD Service automatically (scans ports 11100-11120).
- Triggers a real fingerprint capture via RD Service's `/rd/capture`.
- Tray icon with **Enroll fingerprint** and **Lock now**.
- Enrolled capture is encrypted at rest (AES-256, PBKDF2-derived key from
  a passphrase you set) under `%APPDATA%\PcFingerprintLock\enrolled.dat`.
- Full-screen always-on-top "locked" overlay (JavaFX) that polls the
  scanner once a second while locked.

## What's a placeholder — read before relying on this
`FingerprintMatcher.NotWiredUpPlaceholder` **always returns false**. RD
Service's capture returns a signed PID XML block meant for UIDAI-side
verification, not a template you can diff locally. To get real matching:

1. Ask Mantra support for their **matching SDK** (sometimes called the
   MFS100/MFS110 "Client SDK" or "Biometric Matching SDK") — a separate
   download from the RD Service you already have.
2. It typically ships a native DLL with a `Match(template1, template2)`
   style export.
3. Implement `FingerprintMatcher` calling that DLL via JNA (a sketch of
   this is in the Javadoc comment on the interface).

Once that's wired in, everything else — enrollment storage, the lock
overlay, tray controls — works as-is.

## Important limitation — this is a SOFT lock
This overlay blocks *this app's* window and gives you the fingerprint UX,
but it is not the real Windows secure-desktop lock screen. Someone could
still Alt+Tab to another already-open window, or Ctrl+Alt+Del to switch
users. True OS-level lock/unlock requires writing a Windows **Credential
Provider** (COM component that runs inside Winlogon's secure desktop) —
a much larger, lower-level project (typically C++/C#, not Java). Happy to
scope that out separately if you decide you need real OS-level protection
rather than a soft overlay.

## Next: file-level fingerprint lock
Once matching is wired in, the file-lock feature reuses `RDServiceClient`,
`TemplateStore`, and `FingerprintMatcher` as-is: encrypt the target file
with AES using a key gated behind a successful match, decrypt to a temp
path on unlock, and re-encrypt on close. Say the word and I'll scaffold
that next.
