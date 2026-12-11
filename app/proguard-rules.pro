# Keep Room entities & DAOs
-keep class com.snut.assistant.data.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# Keep Android components & widgets
-keep public class com.snut.assistant.widget.TodayCourseWidgetProvider
-keep public class com.snut.assistant.widget.TodayCourseLargeWidgetProvider
-keep public class com.snut.assistant.widget.HomeworkReminderWidgetProvider
-keep public class com.snut.assistant.widget.CourseCompactWidgetProvider
-keep public class com.snut.assistant.data.WidgetPinnedReceiver
-keep public class com.snut.assistant.notification.ReminderReceiver
-keep public class com.snut.assistant.notification.BootReceiver
-keep public class com.snut.assistant.worker.SyncWorker

# Keep Kyant0 AndroidLiquidGlass (Backdrop) shader & runtime classes
-keep class com.kyant.backdrop.** { *; }

# Keep SNUT CAS & network services
-keep class com.snut.assistant.network.SnutCasAuthService** { *; }
-keep class org.jsoup.** { *; }

# Keep OkHttp / Jsoup / org.json safely
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.jsoup.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.google.errorprone.annotations.**
