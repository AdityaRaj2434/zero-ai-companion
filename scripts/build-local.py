#!/usr/bin/env python3
"""Build the personal APK with bundled dependencies using an installed Android SDK and Java 17.

This is an alternative to Gradle, used for the supplied prototype APK.
The signing key is personal development material: keep it private and backed up.
"""
import argparse
from pathlib import Path
import shutil
import subprocess
import zipfile
import xml.etree.ElementTree as ET
import os

parser = argparse.ArgumentParser()
parser.add_argument('--build-tools', type=Path, required=True)
parser.add_argument('--android-jar', type=Path, required=True)
parser.add_argument('--keystore', type=Path, required=True)
parser.add_argument('--output', type=Path, required=True)
parser.add_argument('--package', default='dev.zero.companion.test')
parser.add_argument('--version-code', default='8')
parser.add_argument('--version-name', default='0.6.1-test')
args = parser.parse_args()
root = Path(__file__).resolve().parent.parent
out = root / 'build' / 'manual'
out.mkdir(parents=True, exist_ok=True)
for sub in ['generated', 'classes', 'dex']:
    directory = out / sub
    if directory.exists(): shutil.rmtree(directory)
    directory.mkdir()
tools = args.build_tools.resolve()
android = args.android_jar.resolve()

def run(*cmd):
    subprocess.run([str(v) for v in cmd], check=True)

run(tools/'aapt2', 'compile', '--dir', root/'app/src/main/res', '-o', out/'resources.zip')
ET.register_namespace('android', 'http://schemas.android.com/apk/res/android')
manifest = ET.parse(root/'app/src/main/AndroidManifest.xml')
manifest.getroot().set('package', args.package)
manifest.write(out/'AndroidManifest.xml', encoding='utf-8', xml_declaration=True)
run(tools/'aapt2', 'link', '-I', android, '--manifest', out/'AndroidManifest.xml',
    '--min-sdk-version', '26', '--target-sdk-version', '36', '--version-code', args.version_code, '--version-name', args.version_name,
    '-A', root/'app/src/main/assets', '--java', out/'generated', '-o', out/'unsigned.apk', out/'resources.zip')
# R class must stay in the source package even for the side-by-side test applicationId.
for generated in (out/'generated').rglob('R.java'):
    text = generated.read_text()
    text = text.replace('package ' + args.package + ';', 'package dev.zero.companion;')
    generated.write_text(text)
sources = sorted((root/'app/src/main/java').rglob('*.java')) + sorted((out/'generated').rglob('*.java'))
libraries = sorted((root/'app/libs').glob('*.jar'))
run('java', 'com.sun.tools.javac.Main', '-encoding', 'UTF-8', '-source', '8', '-target', '8',
    '-classpath', os.pathsep.join(str(p) for p in [android]+libraries), '-d', out/'classes', *sources)
run(tools/'d8', '--lib', android, '--min-api', '26', '--output', out/'dex', *sorted((out/'classes').rglob('*.class')), *libraries)
with zipfile.ZipFile(out/'unsigned.apk', 'a', compression=zipfile.ZIP_DEFLATED) as archive:
    for path in sorted((out/'dex').glob('*.dex')): archive.write(path, path.name)
run(tools/'zipalign', '-f', '-p', '4', out/'unsigned.apk', out/'aligned.apk')
key = args.keystore.resolve()
key.parent.mkdir(parents=True, exist_ok=True)
if not key.exists():
    run('keytool', '-genkeypair', '-keystore', key, '-storepass', 'android', '-keypass', 'android',
        '-alias', 'zerodev', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000',
        '-dname', 'CN=Zero Personal Development, OU=Personal Prototype, O=Zero')
args.output.resolve().parent.mkdir(parents=True, exist_ok=True)
run(tools/'apksigner', 'sign', '--ks', key, '--ks-key-alias', 'zerodev', '--ks-pass', 'pass:android',
    '--key-pass', 'pass:android', '--out', args.output.resolve(), out/'aligned.apk')
run(tools/'apksigner', 'verify', '--verbose', args.output.resolve())
print('Built:', args.output.resolve())
