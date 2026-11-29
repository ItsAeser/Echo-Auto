#!/usr/bin/env python3
"""
Automatically configures Echo Music (com.music.echo) for Android Auto full phone UI:
1. Adds androidx.car.app:app & app-projected to gradle/libs.versions.toml and app/build.gradle.kts
2. Adds ACCESS_SURFACE permission, EchoCarAppService, and automotive_app_desc to AndroidManifest.xml
3. Ensures MainActivity supports multi-window / secondary display resizing in AndroidManifest.xml
"""

from pathlib import Path
import re

ROOT = Path(__file__).resolve().parent.parent


def patch_versions_toml() -> bool:
    toml_path = ROOT / "gradle" / "libs.versions.toml"
    if not toml_path.exists():
        print("[WARN] gradle/libs.versions.toml not found; falling back to direct coordinates.")
        return False

    content = toml_path.read_text(encoding="utf-8")
    changed = False

    if "car-app" not in content and "carApp" not in content:
        content = re.sub(
            r"(\[versions\]\s*\n)",
            '\\1car-app = "1.4.0"\n',
            content,
            count=1,
        )
        changed = True

    if "androidx-car-app" not in content:
        car_libs = (
            'androidx-car-app = { group = "androidx.car.app", name = "app", version.ref = "car-app" }\n'
            'androidx-car-app-projected = { group = "androidx.car.app", name = "app-projected", version.ref = "car-app" }\n'
        )
        content = re.sub(
            r"(\[libraries\]\s*\n)",
            "\\1" + car_libs,
            content,
            count=1,
        )
        changed = True

    if changed:
        toml_path.write_text(content, encoding="utf-8")
        print("[OK] Updated gradle/libs.versions.toml with androidx.car.app 1.4.0")
    else:
        print("[OK] gradle/libs.versions.toml already has androidx.car.app")
    return True


def patch_app_build_gradle(use_catalog: bool):
    bg_path = ROOT / "app" / "build.gradle.kts"
    if not bg_path.exists():
        print("[WARN] app/build.gradle.kts not found.")
        return

    content = bg_path.read_text(encoding="utf-8")
    if "androidx.car.app" in content:
        print("[OK] app/build.gradle.kts already has Car App dependencies")
        return

    if use_catalog:
        dep_block = (
            "\n    implementation(libs.androidx.car.app)\n"
            "    implementation(libs.androidx.car.app.projected)\n"
        )
    else:
        dep_block = (
            '\n    implementation("androidx.car.app:app:1.4.0")\n'
            '    implementation("androidx.car.app:app-projected:1.4.0")\n'
        )

    updated, count = re.subn(
        r"(dependencies\s*\{)",
        "\\1" + dep_block,
        content,
        count=1,
    )
    if count:
        bg_path.write_text(updated, encoding="utf-8")
        print("[OK] Added Car App dependencies to app/build.gradle.kts")


def patch_android_manifest():
    manifest_path = ROOT / "app" / "src" / "main" / "AndroidManifest.xml"
    if not manifest_path.exists():
        print("[WARN] AndroidManifest.xml not found.")
        return

    content = manifest_path.read_text(encoding="utf-8")
    changed = False

    perm_tag = '    <uses-permission android:name="androidx.car.app.ACCESS_SURFACE" />\n'
    if "androidx.car.app.ACCESS_SURFACE" not in content:
        content = re.sub(r"(<application\b)", perm_tag + "\\1", content, count=1)
        changed = True

    # Ensure MainActivity is resizeable so it adapts cleanly to car screen dimensions
    if 'android:name=".MainActivity"' in content and "android:resizeableActivity" not in content:
        content = content.replace(
            'android:name=".MainActivity"',
            'android:name=".MainActivity"\n            android:resizeableActivity="true"',
            1,
        )
        changed = True

    service_block = """
        <service
            android:name="com.music.echo.car.EchoCarAppService"
            android:exported="true"
            android:label="@string/app_name">
            <intent-filter>
                <action android:name="androidx.car.app.CarAppService" />
                <category android:name="androidx.car.app.category.NAVIGATION" />
            </intent-filter>
        </service>
"""

    if "EchoCarAppService" not in content:
        content = content.replace("</application>", service_block + "    </application>", 1)
        changed = True

    if "com.google.android.gms.car.application" not in content:
        meta_block = (
            '        <meta-data\n'
            '            android:name="com.google.android.gms.car.application"\n'
            '            android:resource="@xml/automotive_app_desc" />\n'
        )
        content = content.replace("</application>", meta_block + "    </application>", 1)
        changed = True

    if changed:
        manifest_path.write_text(content, encoding="utf-8")
        print("[OK] Patched AndroidManifest.xml with EchoCarAppService & ACCESS_SURFACE")
    else:
        print("[OK] AndroidManifest.xml already configured")


def main():
    use_catalog = patch_versions_toml()
    patch_app_build_gradle(use_catalog)
    patch_android_manifest()
    print("[DONE] Echo Music Android Auto full phone UI patch complete.")


if __name__ == "__main__":
    main()
