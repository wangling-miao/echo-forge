"""One-time repository namespace normalization."""
from pathlib import Path
import re
import subprocess

ROOT = Path(__file__).resolve().parents[1]


def rename(text):
    def replacement(match):
        source = match.group(0)
        value = "echo-classic" if source.lower() == "surprise12" else "echo"
        if source.isupper():
            return value.upper()
        if source[0].isupper():
            return "EchoClassic" if value == "echo-classic" else "Echo"
        return value
    text = re.sub(r"surprise12|surprise2|surprise", replacement, text, flags=re.I)
    return re.sub(r"\bs12(?=[._:])", "echo", text, flags=re.I)


def rewrite(text):
    text = re.sub(r'("authorList"\s*:\s*\[\s*")Surprise(")', r"\g<1>wangling_miao\2", text)
    text = re.sub(r"('authorList'\s*:\s*\[\s*')Surprise(')", r"\g<1>wangling_miao\2", text)
    text = re.sub(r"(?m)^(mod_authors=)Surprise$", r"\g<1>wangling_miao", text)
    text = re.sub(r'("(?:Specification|Implementation)-Vendor"\s*:\s*")Surprise(")', r"\g<1>wangling_miao\2", text)
    return rename(text)


def main():
    tracked = subprocess.check_output(["git", "ls-files", "-z"], cwd=ROOT).decode("utf-8").split("\0")
    for name in filter(None, tracked):
        if name.startswith((".github/", "scripts/")) or name == "VERSION":
            continue
        path = ROOT / name
        data = path.read_bytes()
        if b"\0" not in data:
            try:
                content = data.decode("utf-8")
            except UnicodeDecodeError:
                pass
            else:
                updated = rewrite(content)
                if updated != content:
                    path.write_bytes(updated.encode("utf-8"))
        destination = ROOT / rename(name)
        if destination != path:
            if destination.exists():
                raise RuntimeError(f"Path collision: {destination}")
            destination.parent.mkdir(parents=True, exist_ok=True)
            path.rename(destination)
    readme = ROOT / "README.md"
    content = readme.read_text(encoding="utf-8")
    content = content.replace("Echo-<Minecraft 版本>-1.2.0.jar", "Echo-<Minecraft 版本>-<Echo 版本>.jar")
    marker = "## 反馈"
    if marker not in content:
        raise RuntimeError("README insertion marker missing")
    content = content.replace(marker, """## 版本兼容性

从 2.0.0 起，模组 ID 和资源命名空间统一为 `echo`。旧版本的物品注册名、进度、配方和札记数据没有自动迁移；建议使用新存档，升级已有存档前请完整备份，并保留旧版 JAR。

## 发布新版本

执行 `python3 scripts/bump-version.py <版本号>` 同步各版本的模组元数据，然后将变更提交并推送到 `main`。GitHub Actions 会构建全部五个 Forge 版本，检查 JAR 内的模组名称及资源命名空间，并在全部成功后创建对应的 GitHub Release。也可推送与 VERSION 一致的 `v<版本号>` 标签，或在 Actions 中手动运行。

""" + marker)
    readme.write_text(content, encoding="utf-8")
    subprocess.run(["python3", "scripts/bump-version.py", (ROOT / "VERSION").read_text().strip()], cwd=ROOT, check=True)
    # This migration is deliberately removed from the normalized source tree.
    Path(__file__).unlink()


if __name__ == "__main__":
    main()
