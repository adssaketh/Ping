# Ping release rules (Phase 7).
#
# Ping is a private app and its crash reports are read in Settings > Logs on the phone, so class and method NAMES are kept
# readable (-dontobfuscate): R8 still removes unused code and optimises, but a stack trace in the Logs screen stays understandable
# without a mapping file.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,*Annotation*

# Nothing else is needed on purpose: the app uses no reflection of its own (checked 11 Nov 2026: no Class.forName / getIdentifier
# for its own classes or resources; `getIdentifier` in PingColors only reads Android's system colours). Room, WorkManager,
# Compose and kotlinx ship their own consumer rules. If a release-only crash ever appears, add a -keep here and say why.
