# Служба вызывается системой по имени из манифеста, R8 сам сохранит её через манифест.
# Метод скрытого API вызывается через рефлексию — его нужно оставить:
-keep class android.app.StatusBarManager { *; }
-dontwarn android.app.StatusBarManager

# Diagnostics names the function that froze the UI, so names and line numbers must survive R8.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
