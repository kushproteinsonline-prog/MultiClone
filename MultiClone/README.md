# MultiClone

Manage a separate copy of an app (second account) using Android's **work profile**.
No root, no APK patching, no reading other apps' data.

## APK banane ka tareeka (GitHub, bina install kiye)
1. github.com par free account banao -> **New repository** (naam: MultiClone).
2. Is folder ki saari files repository mein upload karo (**Add file -> Upload files**). `.github` folder bhi upload hona chahiye.
3. Repository mein **Actions** tab kholo -> "Build APK" chalega (5-10 min).
4. Green tick aane par us run par click karo -> neeche **Artifacts -> MultiClone-debug-apk** download karo.
5. Zip kholo, `app-debug.apk` phone mein bhejo aur install karo ("Install unknown apps" allow karna padega).

## Android Studio se
Open project -> Build > Build Bundle(s)/APK(s) > Build APK(s).
Command line: `gradle :app:assembleDebug` (Gradle 8.9, JDK 17).

## Test kaise karein (real phone par)
1. App kholo -> Home par **Set up work profile** -> Android ka confirm screen.
2. Apps tab -> app select karo -> Add.
3. Home par app ke menu se **Create instance**.
4. Instance tab me "Active" tabhi dikhega jab Android confirm kare.
Emulator par work-profile provisioning kaam nahi karta; real device chahiye.

## Android APIs (aur limits)
| Kaam | API | Zaroorat |
|---|---|---|
| Apps ki list | PackageManager + `<queries>` | normal |
| Work profile banana | `ACTION_PROVISION_MANAGED_PROFILE` | user confirm, device support |
| Work copy check/launch | `LauncherApps` | normal |
| Work profile me install | `DevicePolicyManager.installExistingPackage` | profile owner (work-profile wali MultiClone copy) |
| Remove | system uninstall dialog (work profile me) | user confirm |

Limits: ek phone par ek work profile = har app ki ek extra copy. Kuch phones/companies work profile block karte hain.
Language: system per-app language setting use hoti hai (translations abhi nahi hain).
Privacy policy me "Contact" line ko apni email se bharo.
