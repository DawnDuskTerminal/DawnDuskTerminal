#!/usr/bin/env python3
"""校验仓库内的 Markdown 链接、篇幅与可从源码核实的文档引用。"""

import html
import re
import unicodedata
from pathlib import Path
from urllib.parse import unquote

ROOT = Path(__file__).resolve().parents[1]
SKIP = {"build", "out", "target", "tmp", "temp", "node_modules", "__pycache__"}
LINK = re.compile(
    r'\[(?:[^\]\\]|\\.)*\]\(\s*(?:<([^>]+)>|((?:[^\s()]|\([^()]*\))+))'
    r'''(?:\s+(?:"[^"]*"|'[^']*'|\([^)]*\)))?\s*\)'''
)
REFERENCE = re.compile(r'^ {0,3}\[[^\]]+\]:\s*(?:<([^>]+)>|(\S+))')
CODE = re.compile(r"(?<!`)(`+)(?!`)(.+?)(?<!`)\1(?!`)")
HEADING = re.compile(r"^ {0,3}(#{1,6})\s+(.+?)\s*$")
MOD_ID = re.compile(r"(?<![\w:])dawnduskterminal:([a-z0-9_./-]+)", re.ASCII)


# 跳过注释时保留字符串，避免把 Gradle 路径中的通配符误认为注释开头。
SOURCE_TOKEN = re.compile(r'''"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|//[^\n]*|/\*.*?\*/''', re.DOTALL)
STANDARD_TASKS = {
    'build', 'check', 'clean', 'test', 'jar', 'tasks', 'help', 'compileJava',
    'processResources', 'dependencies', 'spotlessApply', 'spotlessCheck',
}


def pages(root):
    yield from root.glob("*.md")
    for folder in ("docs", "tools"):
        for path in (root / folder).rglob("*.md"):
            if not any(p.startswith('.') or p in SKIP for p in path.relative_to(root).parts):
                yield path


def width(line):
    columns = 0
    for char in line:
        if char == '\t':
            columns += 4 - columns % 4
        elif not unicodedata.combining(char):
            columns += 2 if unicodedata.east_asian_width(char) in ('W', 'F') else 1
    return columns


def markdown(lines):
    fence = None
    for number, line in enumerate(lines, 1):
        if fence:
            if re.fullmatch(r' {0,3}' + fence + r'+\s*', line):
                fence = None
            yield number, line, ''
        elif start := re.match(r' {0,3}(`{3,}|~{3,})', line):
            fence = start[1]
            yield number, line, ''
        else:
            yield number, line, CODE.sub('x', line)


def anchors(lines):
    result = set()
    for _, line, visible in markdown(lines):
        result.update(re.findall(r'<a\s+(?:id|name)=["\']([^"\']+)["\']', visible))
        if not HEADING.match(visible):
            continue
        title = HEADING.match(line)[2]
        title = re.sub(r'\s+#+$', '', title)
        title = LINK.sub(lambda m: m[0][1:m[0].index(']')], title)
        title = html.unescape(re.sub(r'<[^>]+>', '', title)).lower()
        slug = re.sub(r'[^\w -]', '', title).replace(' ', '-')
        name = slug
        index = 0
        while name in result:
            index += 1
            name = f'{slug}-{index}'
        result.add(name)
    return result


def check_link(root, path, target, report, headings):
    if re.match(r'^(?:[a-zA-Z][\w+.-]*:|//)', target):
        return
    location, _, fragment = target.partition('#')
    location = unquote(location.partition('?')[0])
    base = root if location.startswith('/') else path.parent
    dest = base / location.lstrip('/') if location else path
    try:
        dest = dest.resolve()
    except (OSError, RuntimeError, ValueError):
        report('本地链接路径无效', target)
        return
    if not dest.is_relative_to(root) or not dest.exists():
        report('本地链接指向的路径不存在', target)
    elif fragment and dest.suffix.lower() == '.md' and dest.is_file():
        if dest not in headings:
            headings[dest] = anchors(dest.read_text(encoding='utf-8').splitlines())
        if unquote(fragment) not in headings[dest]:
            report('目标页面没有对应的标题锚点', target)


def read(path):
    return path.read_text(encoding='utf-8') if path.is_file() else ''


def source_code(path):
    return SOURCE_TOKEN.sub(lambda m: ' ' if m[0].startswith('/') else m[0], read(path))


def config_keys(source):
    sections = {}
    section = None
    for call, value in re.findall(r'\.(push|pop|define\w*)\s*\(\s*(?:"([\w-]+)")?', source):
        if call == 'push':
            section = sections.setdefault(value, set())
        elif call == 'pop':
            section = None
        elif section is not None:
            section.add(value)
    return sections


def resource_ids(src, java):
    ids = set()
    for folder in ('assets', 'data'):
        base = src / 'resources' / folder / 'dawnduskterminal'
        for path in base.rglob('*'):
            if not path.is_file():
                continue
            relative = path.relative_to(base)
            ids.add(relative.as_posix())
            if relative.parts[0] == 'textures':
                ids.add(relative.relative_to('textures').as_posix())
            # 数据包的注册表目录有多种深度，例如 worldgen/biome 与 tags/worldgen/biome。
            parts = relative.with_suffix('').parts
            for start in range(1, len(parts)):
                ids.add('/'.join(parts[start:]))
    for path in java.rglob('*.java'):
        if path.relative_to(java).parts[0] in {'gametest', 'geckolib3', 'molang', 'frostfleee'}:
            continue
        source = source_code(path)
        # 只采信注册调用和内容标识声明，不把测试、注释或普通的字符串当成注册依据。
        ids.update(re.findall(
            r'\b(?:register\w*\s*\(|\w*ID\s*=)\s*"(?:dawnduskterminal:)?([a-z0-9_./-]+)"',
            source,
        ))
        for pattern in re.findall(r'"([a-z0-9_./-]+%0[1-9]d)"', source):
            for number in re.findall(r'^\s*\w+\((\d+)[,)]', source, re.MULTILINE):
                ids.add(pattern % int(number))
        for base in re.findall(r'\bID\s*=\s*"([a-z0-9_./-]+)"', source):
            for suffix in re.findall(r'\bID\s*\+\s*"([a-z0-9_./-]+)"', source):
                ids.add(base + suffix)
            for prefix in re.findall(r'"([a-z0-9_./-]+)"\s*\+\s*ID\b', source):
                ids.add(prefix + base)
    return ids


def check_ids(line, ids, report):
    for match in MOD_ID.finditer(line):
        value = match[1].rstrip('.')
        if line[match.end():].startswith(('*', '<', '{', '%', '…', '$', '【', '[')) or match[1].endswith('...'):
            continue
        if value in ids:
            continue
        if any(marker in line for marker in ('示例', '例如', '占位', '举例', '假设')):
            report('无法核实示例中的资源标识', match[0], warning=True)
        else:
            report('未找到对应的数据、资源或注册标识', match[0])


def gradle_tasks(gradle):
    tasks = STANDARD_TASKS | set(re.findall(r"""tasks\.(?:register|named)\(\s*['"](\w+)['"]""", gradle))
    # ModDevGradle 根据 runs 中的配置名生成任务，例如 gameTestServer 对应 runGameTestServer。
    runs = re.search(r'^([ \t]*)runs\s*\{(.*?)^\1\}', gradle, re.MULTILINE | re.DOTALL)
    if runs:
        for name in re.findall(r'^\s*(\w+)\s*\{', runs[2], re.MULTILINE):
            tasks.add('run' + name[0].upper() + name[1:])
    return tasks


def check_commands(line, commands, tasks, gradle, report):
    pattern = r'(?<![\w./-])/ddt[ \t]+([\w-]+)(?![\w./-])(?:[ \t]+([\w-]+))?'
    for sub, action in re.findall(pattern, line, re.ASCII):
        if sub not in commands:
            report('未找到对应的子命令', '/ddt ' + sub, warning=True)
        elif sub in {'ysm', 'anomaly'} and action and action not in commands:
            report('未找到对应的子命令', f'/ddt {sub} {action}', warning=True)
    for prop in re.findall(r'(?<![\w./-])-P([\w.-]+)(?![\w./-])', line, re.ASCII):
        if not re.search(r'(?<![\w.-])' + re.escape(prop) + r'(?![\w.-])', gradle):
            report('未找到对应的 Gradle 参数', '-P' + prop, warning=True)
    for invocation in re.findall(r'\./gradlew((?:[ \t]+[a-zA-Z]\w*)+)', line, re.ASCII):
        for task in invocation.split():
            if task not in tasks:
                report('无法从构建脚本核实 Gradle 任务', task, warning=True)


def main(root: Path = ROOT) -> int:
    root = root.resolve()
    src = root / 'src/main'
    java = src / 'java/com/dawnduskterminal'
    sections = config_keys(source_code(java / 'config/DdtConfig.java'))
    command_source = source_code(java / 'command/DdtCommands.java')
    commands = set(re.findall(r'(?<!Component\.)\bliteral\s*\(\s*"([\w-]+)"', command_source))
    gradle = source_code(root / 'build.gradle') + '\n' + read(root / 'gradle.properties')
    tasks = gradle_tasks(gradle)
    ids = resource_ids(src, java)
    headings = {}
    counts = {'error': 0, 'warning': 0}
    documents = sorted(pages(root))

    for path in documents:
        relative = path.relative_to(root).as_posix()
        lines = read(path).splitlines()
        in_docs = relative.startswith('docs/')
        section = None
        for number, line, visible in markdown(lines):
            def report(reason, target, warning=False):
                level = 'warning' if warning else 'error'
                counts[level] += 1
                print(f'{relative}:{number}: {level}: {reason}：{target}')

            if in_docs:
                if number == 301:
                    report('文档超过 300 行', f'{len(lines)} 行')
                columns = width(line)
                if columns > 120:
                    report('行宽超过 120 列', f'{columns} 列')
            for link in LINK.finditer(visible):
                check_link(root, path, link[1] or link[2], report, headings)
            if reference := REFERENCE.match(visible):
                check_link(root, path, reference[1] or reference[2], report, headings)
            if relative == 'plan.md':
                continue
            if relative == 'docs/development/configuration.md':
                if visible.startswith('## '):
                    section = line[3:].strip(' `')
                if section and visible and (item := re.match(r'^\s*[-*+]\s+`([\w-]+)`', line)):
                    if item[1] not in sections.get(section, set()):
                        report('未定义此配置项', f'{section}.{item[1]}')
            text = LINK.sub('', line)
            for group, key in re.findall(r'(?<![\w./])([\w-]+)\.([\w-]+)(?![\w./])', text, re.ASCII):
                if group in sections and key not in sections[group] and key not in {'md', 'json', 'java', 'png'}:
                    report('未定义此配置项', f'{group}.{key}')
            check_ids(line, ids, report)
            check_commands(line, commands, tasks, gradle, report)
    print(f"已检查 {len(documents)} 份文档，发现 {counts['error']} 个错误、{counts['warning']} 个警告。")
    return int(counts['error'] > 0)


if __name__ == '__main__':
    raise SystemExit(main())
