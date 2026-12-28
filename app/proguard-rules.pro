# Keep rules for Cirrus release builds (expanded in later phases as needed).

# commons-suncalc references SpotBugs' compile-only @Nullable, which is not shipped at runtime.
-dontwarn edu.umd.cs.findbugs.annotations.Nullable
