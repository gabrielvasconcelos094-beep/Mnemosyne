# Jackson (pulled by java-fsrs) has optional integrations that are absent on Android.
-dontwarn com.fasterxml.jackson.databind.ext.**
-dontwarn java.beans.**

# kotlinx.serialization: keep generated serializers for the course package model.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class app.mnemosyne.** {
    *** Companion;
}
-keepclasseswithmembers class app.mnemosyne.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# java-fsrs is compiled with Lombok; its @Generated/@NonNull annotations are not needed at runtime.
-dontwarn lombok.Generated
-dontwarn lombok.NonNull
