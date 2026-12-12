# Unused library code is removed; the app's own code is kept as it is (it's small), with its names:
# saved background jobs and alarms refer to classes by name.
-dontobfuscate
-keep class com.nisredvoznje.app.** { *; }

# Supporter pack: the Play app finds its billing class by name (ui/Billing.kt)
-keep class com.nisredvoznje.app.billing.PlayBilling { <init>(); }
