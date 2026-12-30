set -e
mkdir -p app/src/main/java/com/example/shadowing app/src/main/assets
cp MainActivity.java app/src/main/java/com/example/shadowing/
cp index.html app/src/main/assets/
cp AndroidManifest.xml app/src/main/
mkdir -p app/src/main/res/drawable
cp icon.png app/src/main/res/drawable/
cat > settings.gradle <<'X'
pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
include ':app'
X
cat > app/build.gradle <<'X'
plugins { id 'com.android.application' version '8.7.3' }
android {
  namespace 'com.example.shadowing'
  compileSdk 35
  signingConfigs { debug { storeFile file('../debug.p12'); storeType 'pkcs12'; storePassword 'android'; keyAlias 'androiddebugkey'; keyPassword 'android' } }
  defaultConfig { applicationId 'com.example.shadowing'; minSdk 24; targetSdk 34; versionCode 1; versionName '1.0' }
}
X
gradle :app:assembleDebug
