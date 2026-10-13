# Arcane Arithmetic release ProGuard/R8 rules.
#
# The app is plain Java with no reflection, no serialization and no annotation
# processing, so R8's defaults plus the rules AGP derives from the manifest and
# XML layouts are sufficient. Keep this file as the place to add rules if that
# ever changes (e.g. a future plugin or reflective factory).
#
# Custom views referenced from layouts are kept automatically by the Android
# Gradle Plugin's generated resource keep rules; Activities/services declared in
# the manifest are kept automatically as well.

# Keep line numbers for readable release crash reports while still shrinking.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
