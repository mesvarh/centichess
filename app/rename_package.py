import os
import shutil

old_pkg = "com.example"
new_pkg = "com.mtk.centichess"

old_dir_main = "app/src/main/java/com/example"
new_dir_main = "app/src/main/java/com/mtk/centichess"

old_dir_test = "app/src/test/java/com/example"
new_dir_test = "app/src/test/java/com/mtk/centichess"

# 1. Process build.gradle.kts and AndroidManifest.xml
files_to_update = [
    "app/build.gradle.kts",
    "app/src/main/AndroidManifest.xml"
]

# Find all kotlin files
for root, dirs, files in os.walk("app/src"):
    for file in files:
        if file.endswith(".kt"):
            files_to_update.append(os.path.join(root, file))

for path in files_to_update:
    if os.path.exists(path):
        with open(path, "r", encoding="utf-8") as f:
            content = f.read()
        new_content = content.replace(old_pkg, new_pkg)
        if new_content != content:
            with open(path, "w", encoding="utf-8") as f:
                f.write(new_content)
            print(f"Updated: {path}")

# 2. Move directory structure for main source
if os.path.exists(old_dir_main):
    os.makedirs(new_dir_main, exist_ok=True)
    for root, dirs, files in os.walk(old_dir_main):
        rel = os.path.relpath(root, old_dir_main)
        dest = os.path.join(new_dir_main, rel) if rel != "." else new_dir_main
        os.makedirs(dest, exist_ok=True)
        for file in files:
            src_file = os.path.join(root, file)
            dest_file = os.path.join(dest, file)
            shutil.move(src_file, dest_file)

# 3. Move directory structure for test source
if os.path.exists(old_dir_test):
    os.makedirs(new_dir_test, exist_ok=True)
    for root, dirs, files in os.walk(old_dir_test):
        rel = os.path.relpath(root, old_dir_test)
        dest = os.path.join(new_dir_test, rel) if rel != "." else new_dir_test
        os.makedirs(dest, exist_ok=True)
        for file in files:
            src_file = os.path.join(root, file)
            dest_file = os.path.join(dest, file)
            shutil.move(src_file, dest_file)

# 4. Cleanup old empty com/example directories
for base in ["app/src/main/java", "app/src/test/java"]:
    example_path = os.path.join(base, "com", "example")
    if os.path.exists(example_path):
        shutil.rmtree(example_path, ignore_errors=True)

print("Package rename completed successfully.")
