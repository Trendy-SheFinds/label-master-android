# Label Master Android

A native Android client for the existing Label Master service, `https://label-master.onrender.com`. It calls the `/api/process` endpoint with the same multipart fields as the website. It does not replace or modify the Render backend. Requires internet and an available server.

## Build an APK without Android Studio

1. Create a separate private GitHub repository, e.g. `label-master-android`. Keep the Render web repository unchanged.
2. Extract this ZIP and upload the contents at the repository root: `app/`, `build.gradle`, `settings.gradle`, `gradle.properties`, `README.md`, `.gitignore` and `.github/workflows/build-apk.yml`.
3. If the hidden `.github` folder was not uploaded, use GitHub **Add file → Create new file**, enter `.github/workflows/build-apk.yml` as the filename, and paste the included workflow's contents. Commit on the default branch.
4. Open **Actions → Build Label Master APK → Run workflow** (select the branch and confirm). The push on `main` also starts the build if Actions is enabled.
5. After the job succeeds, open the run, scroll to **Artifacts**, and download `Label-Master-APK`. Extract the artifact ZIP to get `Label-Master.apk`.
6. Transfer it to your Android phone and install from Files. Android may ask you to allow installation from that specific source. Disable that permission after installing if desired.

The workflow builds an installable debug-signed APK for personal testing. It is not a production-signed or Play Store release. Different CI runs may generate different debug keys; Android might require uninstalling the old test app before installing a later one. For stable upgrades use your own private release keystore and GitHub Secrets, never commit the key or password.

## Use
- Pick Label Cropper or AWB Paste. AWB is available only for Meesho and Snapdeal, matching the existing server.
- Choose the marketplace, output size, and original PDF, then process. If server protection is enabled, open Server login and enter your existing credentials. Credentials are not hardcoded or persisted by the app.
- Save the returned PDF through Android's document picker, then open in Files to print or share. 30 MB input cap, 100 MB output cap. Server page and format limits still apply.
- Network requests run off the UI thread. The first request to a sleeping Render service may take longer. Processing speed depends on that server and the connection.
- The app uses HTTPS only and sends files to the configured server. No broad storage permission; temporary files are in app-private cache and removed after normal processing/saving. Android may retain cache if the app is killed unexpectedly; clear app cache if necessary. Only process orders you are authorized to handle.

## Local build (optional)
Android Studio / JDK 17, Android SDK 35, Gradle 8.9. Open this folder and build a debug APK. No third-party app dependencies besides the Android build plugin.

## Verification limits
The project is source-ready. No Android SDK or Gradle was available in the authoring environment, so the APK itself has not been built or device-tested. The live endpoint could not be independently reached there. The API field names were checked against the previously supplied server source. The GitHub workflow verifies the APK signature after building; test uploads and downloads on a real device before use.
