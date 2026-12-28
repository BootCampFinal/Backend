"""Backend 코드 구조 검사. 규칙의 원본은 Docs의 conventions.md다.

레포 맨 위 폴더에서 실행한다: python .github/scripts/structure_check.py
"""
import re
import sys
from pathlib import Path

# conventions.md의 표와 같아야 한다. common은 모든 기능이 쓸 수 있다.
ALLOWED = {
    "common": set(),
    "user": set(),
    "room": {"user"},
    "publicplace": set(),
    "trip": {"room", "publicplace"},
    "realtime": {"room"},
    "history": {"user", "room"},
    "state": {"user", "room", "trip", "realtime"},
}
SOURCE = Path("src/main/java")


def strip_comments(text):
    return re.sub(r"/\*.*?\*/|//[^\n]*", "", text, flags=re.S)


def check_file(path, root_dir, root_package):
    text = strip_comments(path.read_text(encoding="utf-8"))
    parts = path.relative_to(root_dir).parts
    errors = []
    if len(parts) > 1:  # 맨 위의 Application 파일은 검사하지 않는다
        me = parts[0]
        if me not in ALLOWED:
            return [f"{me} 기능이 conventions.md의 표에 없습니다. 표와 이 검사에 먼저 더해 주세요."]
        used = re.findall(rf"\b{re.escape(root_package)}\.([a-z]\w*)\.(\w+|\*)", text)
        for other, inner in sorted(set(used)):
            if other in (me, "common") and not (me == "common" and other != me):
                continue
            if other not in ALLOWED[me]:
                errors.append(f"{me}에서 {other}를 부를 수 없습니다. conventions.md의 「기능 사이에 걸친 일」을 보세요.")
            elif inner != "api":
                errors.append(f"{other}.{inner}를 직접 부릅니다. {other}.api만 부르세요.")
    if path.stem.endswith("Controller") and re.search(r"\b\w*Repository\b", text):
        errors.append("Controller에서 Repository를 직접 씁니다. Service를 거치세요.")
    if re.search(r"@Entity\b", text) and re.search(r"@(Setter|Data)\b|\bpublic\s+\w+\s+set[A-Z]\w*\s*\(", text):
        errors.append("Entity에 public setter가 있습니다. 뜻이 있는 메서드로 바꾸세요.")
    return errors


def main():
    files = sorted(SOURCE.rglob("*.java"))
    apps = [f for f in files if re.search(r"@SpringBootApplication\b", strip_comments(f.read_text(encoding="utf-8")))]
    if len(apps) != 1:
        print(f"::error::@SpringBootApplication이 있는 파일이 하나여야 합니다. 지금 {len(apps)}개입니다.")
        return 1
    root_dir = apps[0].parent
    root_package = ".".join(root_dir.relative_to(SOURCE).parts)
    count = 0
    for file in files:
        if root_dir not in file.parents:
            errors = [f"{root_package} 패키지 밖에 있습니다."]
        else:
            errors = check_file(file, root_dir, root_package)
        for error in errors:
            count += 1
            print(f"::error file={file.as_posix()}::{file.name}: {error}")
    print(f"구조 검사: 파일 {len(files)}개, 오류 {count}개")
    return 1 if count else 0


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    sys.exit(main())
