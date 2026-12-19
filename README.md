# נגן מוזיקה אופליין מתקדם עם מנוע תמלול מילים (Android)

פרויקט אנדרואיד מלא (Kotlin + Jetpack Compose + Material 3 + Media3 + Room FTS + C++ NEON + ONNX Runtime Mobile), הפועל **ב-100% אופליין** ללא הרשאת `INTERNET`.

## איך מקמפלים ל-APK אוטומטית דרך GitHub Actions?
1. פתח ריפוזיטורי חדש בחשבון ה-GitHub שלך.
2. חלץ את קובץ ה-ZIP וגרור את כל הקבצים והתיקיות (כולל `.github/workflows/build-apk.yml`) לריפוזיטורי.
3. לחץ על **Commit changes**.
4. עבור ללשונית **Actions** ב-GitHub — תוך כ-4–6 דקות יתקמפלו אוטומטית קובצי `app-debug.apk` ו-`app-release-unsigned.apk` ויופיעו תחת **Artifacts** להורדה ולהתקנה על המכשיר/נגן.

## איך מייבאים מודל תמלול עברית (ONNX) לאפליקציה?
1. הורד במחשב מודל פתוח בפורמט `.onnx` (למשל מודל עברי של **ivrit-ai** בפורמט ONNX או Whisper tiny/base int8 ONNX).
2. העתק את קובץ ה-`.onnx` לזיכרון המכשיר/נגן (או הכנס אותו לתיקייה `app/src/main/assets/models/` לפני הקימפול כדי שייכלל כברירת מחדל).
3. באפליקציה, פתח **הגדרות ← ניהול מודלי תמלול ← ייבא מודל .onnx מהמכשיר** ובחר את הקובץ.
