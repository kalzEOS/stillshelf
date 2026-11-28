#!/usr/bin/env python3
"""Run isolated theme UI tests without Gradle's connected-test uninstall cleanup.

Requires an installed, debuggable StillShelf app. Never clears data, uninstalls,
or restores a backup automatically. Backups contain private app data: keep local.
"""

import argparse
import hashlib
import os
from pathlib import Path
import re
import subprocess
import tarfile
import tempfile

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "com.stillshelf.app"
TEST_CLASS = PACKAGE + ".ui.screens.appearance.ThemesStylesScreenTest"
PREFERENCES = "files/datastore/session_preferences.preferences_pb"


def run(command, **kwargs):
    return subprocess.run(command, cwd=ROOT, check=True, **kwargs)


def connected_device(output, requested=None):
    devices = re.findall(r"^(\S+)\s+device(?:\s|$)", output, re.MULTILINE)
    if requested is not None and requested in devices:
        return requested
    if requested is None and len(devices) == 1:
        return devices[0]
    raise RuntimeError("Select one connected, authorized phone with --serial.")


def tests_passed(output):
    return bool(re.search(r"\bOK \(\d+ tests?\)", output)) and not any(
        marker in output for marker in ("FAILURES!!!", "INSTRUMENTATION_FAILED", "Process crashed")
    )


def playback_is_active(sessions, audio):
    # Released/inactive sessions may retain an old PLAYING state. Actual audio still takes priority.
    for session in sessions.split("package=")[1:]:
        if re.search(r"^\s*active=true\s*$", session, re.MULTILINE) and re.search(
            r"state=(?:PLAYING\(3\)|3)(?:,|\s)", session
        ):
            return True
    current_audio = audio.split("### Playback activity", 1)[0]
    return bool(re.search(r"^.*AudioPlaybackConfiguration\b.*\bstate:started\b", current_audio, re.MULTILINE))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial")
    parser.add_argument("--skip-build", action="store_true", help="Use existing locally assembled debug APKs")
    args = parser.parse_args()
    branch = subprocess.check_output(["rtk", "git", "branch", "--show-current"], cwd=ROOT, text=True).strip()
    if branch == "main" or not branch:
        raise RuntimeError("Run theme development tests from beta or its feature branch, never main.")
    serial = connected_device(subprocess.check_output(["rtk", "adb", "devices"], text=True), args.serial)

    def adb(*command, binary=False):
        if "uninstall" in command or "clear" in command:
            raise RuntimeError("Destructive device commands are prohibited by this runner.")
        return subprocess.check_output(["rtk", "adb", "-s", serial, *command], text=not binary)

    if not adb("shell", "pm", "path", PACKAGE).strip().startswith("package:"):
        raise RuntimeError("Install the development app first; this runner requires an existing app to back up.")
    if not args.skip_build:
        run(["rtk", "err", "./gradlew", ":app:assembleGithubDebug", ":app:assembleGithubDebugAndroidTest",
             "--max-workers=1", "-Pkotlin.daemon.jvmargs=-Xmx3072m"])
    apks = [ROOT / "app/build/outputs/apk/github/debug/app-github-debug.apk",
            ROOT / "app/build/outputs/apk/androidTest/github/debug/app-github-debug-androidTest.apk"]
    if not all(apk.is_file() for apk in apks):
        raise RuntimeError("Both debug APKs must be assembled before touching the installed app.")

    # This runner is for readonly mocked-view-model theme tests. Do not interrupt listening.
    sessions = adb("shell", "dumpsys", "media_session")
    audio = adb("shell", "dumpsys", "audio")
    if playback_is_active(sessions, audio):
        raise RuntimeError("Pause active playback before running isolated UI tests.")
    adb("shell", "am", "force-stop", PACKAGE)
    backup_dir = Path(tempfile.mkdtemp(prefix="stillshelf-theme-test-"))  # mode 0700
    backup = backup_dir / "app-data.tar"
    directories = adb("shell", "run-as", PACKAGE, "ls").split()
    directories = [name for name in ("files", "databases", "shared_prefs") if name in directories]
    if "files" not in directories:
        raise RuntimeError("No readable app-data directory; refusing to run without a backup.")
    remote_backup = "cache/" + backup_dir.name + ".tar"
    adb("shell", "run-as", PACKAGE, "tar", "-cf", remote_backup, *directories)
    data = adb("exec-out", "run-as", PACKAGE, "cat", remote_backup, binary=True)
    with os.fdopen(os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), "wb") as stream:
        stream.write(data)
    digest = hashlib.sha256(data).hexdigest()
    if digest != adb("shell", "run-as", PACKAGE, "sha256sum", remote_backup).split()[0]:
        raise RuntimeError("Backup transfer failed verification; no APKs were installed.")
    with tarfile.open(backup) as archive:
        preferences = archive.extractfile(PREFERENCES)
        if preferences is None:
            raise RuntimeError("Preference backup missing; no APKs were installed.")
        before = hashlib.sha256(preferences.read()).hexdigest()
    print("Verified private backup:", backup, flush=True)

    for apk in apks:
        print(adb("install", "-r", str(apk)), end="", flush=True)
    result = adb("shell", "am", "instrument", "-w", "-e", "class", TEST_CLASS,
                 PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner")
    print(result, flush=True)
    if not adb("shell", "pm", "path", PACKAGE).strip().startswith("package:"):
        raise RuntimeError("App retention check failed. The private backup was retained.")
    if before != adb("shell", "run-as", PACKAGE, "sha256sum", PREFERENCES).split()[0]:
        raise RuntimeError("Preferences changed unexpectedly. Backup retained; no automatic restore attempted.")
    if not tests_passed(result):
        raise RuntimeError("UI tests failed; app and data were retained.")
    print("Theme UI tests passed; installed app and saved preferences retained.")
    adb("shell", "am", "start", "-n", PACKAGE + "/.MainActivity")


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, subprocess.CalledProcessError, tarfile.TarError, OSError, KeyError) as error:
        raise SystemExit(str(error))
