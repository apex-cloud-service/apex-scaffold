#!/usr/bin/env python3
"""代码注释规范只读审计工具（Java 主代码/测试代码/活跃 Shell 脚本）。

判据来源：AGENTS.md B7、docs/specs/project-governance.md §6、docs/04-development/development-standards.md 第 4 章。
工具只读源码，不修改任何业务文件；报告写入 _tmp/code-comment-audit/。
"""

from __future__ import annotations

import argparse
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path
from typing import Iterable

ROOT_DEFAULT = Path(__file__).resolve().parents[3]
EXCLUDED_DIRS = {
    "target",
    ".git",
    "node_modules",
    "_tmp",
    "logs",
    "docs",
    "backups",
    "data",
    ".trae",
    ".workbuddy",
    ".zcode",
    ".idea",
    ".vscode",
}
SHELL_EXCLUDED_PREFIXES = ("scripts/archive/", "scripts/ci/source-archive/")
ALLOWED_SERVICE_H2 = {"职责范围", "线程安全性", "设计说明", "使用示例"}
JAVA_MODIFIERS = {
    "public",
    "protected",
    "private",
    "static",
    "final",
    "abstract",
    "synchronized",
    "native",
    "default",
    "strictfp",
    "sealed",
    "non-sealed",
    "transient",
    "volatile",
}
TYPE_KEYWORDS = {"class", "interface", "enum", "record", "@interface"}


@dataclass
class Token:
    kind: str
    text: str
    line: int


@dataclass
class Javadoc:
    text: str
    start_line: int
    end_line: int
    next_token: int = -1


@dataclass
class Finding:
    rule: str
    path: str
    line: int
    message: str
    severity: str = "error"


@dataclass
class MethodInfo:
    name: str
    return_type: str
    params: list[str] = field(default_factory=list)
    throws: list[str] = field(default_factory=list)
    has_override: bool = False
    is_constructor: bool = False
    is_builder_setter: bool = False
    is_accessor: bool = False
    modifiers: set[str] = field(default_factory=set)


def tokenize_java(source: str) -> tuple[list[Token], list[Javadoc], list[tuple[int, str]]]:
    """返回代码 token、Javadoc 块与行注释（行号, 内容）。"""
    tokens: list[Token] = []
    docs: list[Javadoc] = []
    line_comments: list[tuple[int, str]] = []
    i = 0
    n = len(source)
    line = 1
    pending_doc: Javadoc | None = None

    def emit(kind: str, text: str, token_line: int) -> None:
        nonlocal pending_doc
        if pending_doc is not None and pending_doc.next_token < 0:
            pending_doc.next_token = len(tokens)
            pending_doc = None
        tokens.append(Token(kind, text, token_line))

    while i < n:
        ch = source[i]
        if ch == "\n":
            line += 1
            i += 1
            continue
        if ch.isspace():
            i += 1
            continue
        if source.startswith("//", i):
            end = source.find("\n", i)
            if end == -1:
                end = n
            line_comments.append((line, source[i + 2 : end]))
            i = end
            continue
        if source.startswith("/*", i):
            is_doc = source.startswith("/**", i) and not source.startswith("/**/", i)
            end = source.find("*/", i + 2)
            if end == -1:
                end = n - 2
            block = source[i : end + 2]
            start_line = line
            line += block.count("\n")
            if is_doc:
                pending_doc = Javadoc(block, start_line, line)
                docs.append(pending_doc)
            i = end + 2
            continue
        if source.startswith('"""', i):
            end = source.find('"""', i + 3)
            if end == -1:
                end = n - 3
            block = source[i : end + 3]
            start_line = line
            line += block.count("\n")
            emit("string", block, start_line)
            i = end + 3
            continue
        if ch in ('"', "'"):
            quote = ch
            j = i + 1
            while j < n:
                if source[j] == "\\":
                    j += 2
                    continue
                if source[j] == quote:
                    j += 1
                    break
                if source[j] == "\n":
                    line += 1
                j += 1
            emit("string" if quote == '"' else "char", source[i:j], line)
            i = j
            continue
        if ch.isalpha() or ch in "_$":
            j = i + 1
            while j < n and (source[j].isalnum() or source[j] in "_$"):
                j += 1
            emit("ident", source[i:j], line)
            i = j
            continue
        if ch.isdigit():
            j = i + 1
            while j < n and (source[j].isalnum() or source[j] in "._"):
                j += 1
            emit("number", source[i:j], line)
            i = j
            continue
        emit("symbol", ch, line)
        i += 1
    if pending_doc is not None and pending_doc.next_token < 0:
        pending_doc.next_token = len(tokens)
    return tokens, docs, line_comments


def strip_javadoc(text: str) -> str:
    body = text
    if body.startswith("/**"):
        body = body[3:]
    if body.endswith("*/"):
        body = body[:-2]
    lines = []
    for raw in body.splitlines():
        line = raw.strip()
        if line.startswith("*"):
            line = line[1:]
            if line.startswith(" "):
                line = line[1:]
        lines.append(line)
    return "\n".join(lines).strip()


def remove_code_blocks(text: str) -> str:
    text = re.sub(r"<pre>.*?</pre>", " ", text, flags=re.S | re.I)
    text = re.sub(r"<code>.*?</code>", " ", text, flags=re.S | re.I)
    text = re.sub(r"\{@code\s+.*?\}", " ", text, flags=re.S)
    text = re.sub(r"\{@literal\s+.*?\}", " ", text, flags=re.S)
    return text


def has_cjk(text: str) -> bool:
    return bool(re.search(r"[\u4e00-\u9fff]", text))


def javadoc_tags(text: str) -> dict[str, list[str]]:
    tags: dict[str, list[str]] = {}
    for match in re.finditer(r"(?m)^\s*\*?\s*@(\w+)\b(.*)$", text):
        tags.setdefault(match.group(1), []).append(match.group(2).strip())
    return tags


def skip_annotations(tokens: list[Token], idx: int) -> tuple[int, bool]:
    has_override = False
    while idx < len(tokens):
        if tokens[idx].text != "@":
            break
        if idx + 1 >= len(tokens):
            break
        name = tokens[idx + 1].text
        if name == "interface":
            break
        if name == "Override":
            has_override = True
        idx += 2
        # 支持全限定注解名，如 @lombok.NoArgsConstructor
        while idx + 1 < len(tokens) and tokens[idx].text == ".":
            idx += 2
        if idx < len(tokens) and tokens[idx].text == "(":
            depth = 0
            while idx < len(tokens):
                if tokens[idx].text == "(":
                    depth += 1
                elif tokens[idx].text == ")":
                    depth -= 1
                    if depth == 0:
                        idx += 1
                        break
                idx += 1
    return idx, has_override


def skip_decl_prefix(tokens: list[Token], idx: int) -> tuple[int, bool]:
    """跳过声明前的注解与修饰符，返回 (声明关键字/类型起点, 是否有 @Override)。"""
    idx, has_override = skip_annotations(tokens, idx)
    while idx < len(tokens) and tokens[idx].text in JAVA_MODIFIERS:
        idx += 1
        idx, extra = skip_annotations(tokens, idx)
        has_override = has_override or extra
    return idx, has_override


def parse_type_decl(tokens: list[Token], idx: int) -> tuple[str | None, int]:
    start = idx
    while idx < len(tokens) and tokens[idx].text in JAVA_MODIFIERS:
        idx += 1
    if idx < len(tokens) and tokens[idx].text == "@" and idx + 1 < len(tokens) and tokens[idx + 1].text == "interface":
        return "@interface", idx + 1
    if idx < len(tokens) and tokens[idx].text in TYPE_KEYWORDS:
        return tokens[idx].text, idx
    return None, start


def parse_method(
    tokens: list[Token], idx: int, has_override: bool, modifiers: set[str] | None = None
) -> MethodInfo | None:
    """尝试把 idx 处的声明解析为方法/构造器；不是则返回 None。"""
    start = idx
    while idx < len(tokens) and tokens[idx].text in JAVA_MODIFIERS:
        idx += 1
    if idx >= len(tokens):
        return None
    # 字段/常量：出现 = 或 ; 早于 ( 则不是方法
    probe = idx
    while probe < len(tokens) and tokens[probe].text not in ("(", ";", "=", "{", ",", "}"):
        probe += 1
    if probe >= len(tokens) or tokens[probe].text != "(":
        return None
    # 找方法名：'(' 前一个 ident
    if probe == idx:
        return None
    name = tokens[probe - 1].text
    if not re.match(r"^[A-Za-z_$][\w$]*$", name):
        return None
    # 枚举常量（全大写下划线）不是方法/构造器
    if name.isupper():
        return None
    # 找匹配的 )
    depth = 0
    end_paren = probe
    for k in range(probe, len(tokens)):
        if tokens[k].text == "(":
            depth += 1
        elif tokens[k].text == ")":
            depth -= 1
            if depth == 0:
                end_paren = k
                break
    if depth != 0:
        return None
    # 返回类型 / 构造器判断
    prefix = [t.text for t in tokens[idx : probe - 1]]
    return_type = " ".join(prefix).strip()
    is_ctor = not return_type or name[0].isupper() and return_type == ""
    # 若 prefix 是类名（构造器），返回类型为空
    if return_type == "":
        is_ctor = True
    # 参数解析
    params: list[str] = []
    part: list[Token] = []
    depth_angle = 0
    depth_round = 0
    depth_square = 0
    for k in range(probe + 1, end_paren):
        t = tokens[k]
        if t.text == "<":
            depth_angle += 1
        elif t.text == ">":
            depth_angle = max(0, depth_angle - 1)
        elif t.text == "(":
            depth_round += 1
        elif t.text == ")":
            depth_round -= 1
        elif t.text == "[":
            depth_square += 1
        elif t.text == "]":
            depth_square -= 1
        if t.text == "," and depth_angle == 0 and depth_round == 0 and depth_square == 0:
            params.append(parse_param(part))
            part = []
        else:
            part.append(t)
    if part:
        params.append(parse_param(part))
    params = [p for p in params if p]
    # throws
    throws: list[str] = []
    k = end_paren + 1
    while k < len(tokens) and tokens[k].text not in ("{", ";"):
        if tokens[k].text == "throws":
            k += 1
            current: list[str] = []
            while k < len(tokens) and tokens[k].text not in ("{", ";"):
                if tokens[k].text == ",":
                    throws.append("".join(current).strip())
                    current = []
                else:
                    current.append(tokens[k].text)
                k += 1
            if current:
                throws.append("".join(current).strip())
            break
        k += 1
    lowered = name.lower()
    is_accessor = (
        (lowered.startswith("get") or lowered.startswith("is")) and len(params) == 0
    ) or (lowered.startswith("set") and len(params) == 1)
    is_builder_setter = return_type.endswith("Builder")
    return MethodInfo(
        name=name,
        return_type=return_type,
        params=params,
        throws=throws,
        has_override=has_override,
        is_constructor=is_ctor,
        is_builder_setter=is_builder_setter,
        is_accessor=is_accessor,
        modifiers=modifiers or set(),
    )


def parse_param(tokens: list[Token]) -> str:
    cleaned = [t for t in tokens if t.text not in JAVA_MODIFIERS and t.text != "final"]
    if not cleaned:
        return ""
    # 去掉注解
    result: list[Token] = []
    i = 0
    while i < len(cleaned):
        if cleaned[i].text == "@" and i + 1 < len(cleaned):
            i += 2
            if i < len(cleaned) and cleaned[i].text == "(":
                depth = 0
                while i < len(cleaned):
                    if cleaned[i].text == "(":
                        depth += 1
                    elif cleaned[i].text == ")":
                        depth -= 1
                        if depth == 0:
                            i += 1
                            break
                    i += 1
            continue
        result.append(cleaned[i])
        i += 1
    if not result:
        return ""
    name = result[-1].text
    if name == "...":
        name = result[-2].text if len(result) >= 2 else ""
    return name


def is_void_like(return_type: str) -> bool:
    compact = re.sub(r"\s+", "", return_type)
    compact = re.sub(r"^<[^>]*>", "", compact)
    compact = compact.replace("reactor.core.publisher.", "")
    return compact == "void" or bool(re.fullmatch(r"(Mono|Flux)<Void>", compact))


def brace_depths(tokens: list[Token]) -> list[int]:
    depths: list[int] = []
    depth = 0
    for tok in tokens:
        depths.append(depth)
        if tok.text == "{":
            depth += 1
        elif tok.text == "}":
            depth = max(0, depth - 1)
    return depths


def modifiers_between(tokens: list[Token], start: int, end: int) -> set[str]:
    return {t.text for t in tokens[start:end] if t.text in JAVA_MODIFIERS}


def enclosing_type_kind(tokens: list[Token], idx: int) -> str | None:
    """返回 idx 所在最内层类型声明的关键字（class/interface/enum/record）。"""
    best: tuple[int, str] | None = None
    for i, tok in enumerate(tokens[:idx]):
        if tok.text not in ("class", "interface", "enum", "record"):
            continue
        # 找类型体起始 {
        j = i + 1
        while j < len(tokens) and tokens[j].text not in ("{", ";"):
            j += 1
        if j >= len(tokens) or tokens[j].text != "{":
            continue
        depth = 0
        end = j
        for k in range(j, len(tokens)):
            if tokens[k].text == "{":
                depth += 1
            elif tokens[k].text == "}":
                depth -= 1
                if depth == 0:
                    end = k
                    break
        if j < idx < end:
            if best is None or j > best[0]:
                best = (j, tok.text)
    return best[1] if best else None


def check_java_file(path: Path, root: Path, scope: str) -> list[Finding]:
    source = path.read_text(encoding="utf-8", errors="replace")
    tokens, docs, line_comments = tokenize_java(source)
    depths = brace_depths(tokens)
    findings: list[Finding] = []
    rel = str(path.relative_to(root))
    # 1) 相邻重复 JavaDoc / 空 JavaDoc
    for m in re.finditer(r"/\*\*(?:(?!\*/).)*?\*/\s*/\*\*", source, flags=re.S):
        line = source[: m.start()].count("\n") + 1
        findings.append(Finding("duplicate-doc", rel, line, "相邻叠放多个 JavaDoc 块"))
    for doc in docs:
        body = strip_javadoc(doc.text)
        if not body:
            findings.append(Finding("empty-doc", rel, doc.start_line, "空 JavaDoc 块"))
    # 2) 方法文档检查
    for doc in docs:
        idx, has_override = skip_decl_prefix(tokens, doc.next_token)
        if idx >= len(tokens):
            continue
        mods = modifiers_between(tokens, doc.next_token, idx)
        type_kind, _ = parse_type_decl(tokens, idx)
        if type_kind:
            if scope == "main" and depths[idx] == 0 and (mods & {"public", "protected"}):
                check_type_doc(doc, rel, findings)
            continue
        method = parse_method(tokens, idx, has_override, mods)
        if method:
            is_interface_method = enclosing_type_kind(tokens, idx) == "interface"
            is_visible = bool(method.modifiers & {"public", "protected"}) or is_interface_method
            if scope == "main" and is_visible:
                check_method_doc(doc, method, rel, findings, is_interface_method or "abstract" in method.modifiers)
            continue
        # 常量/枚举常量文档检查留给专门扫描
    # 3) 类级文档检查（遍历所有类型声明，含没有 JavaDoc 的）
    if scope == "main":
        check_type_declarations(tokens, docs, depths, rel, findings)
        check_enum_and_constant_docs(tokens, docs, rel, findings)
    # 4) 行注释检查
    source_lines = source.splitlines()
    for line_no, comment in line_comments:
        stripped = comment.strip()
        if not stripped:
            continue
        context = "\n".join(source_lines[max(0, line_no - 6) : line_no - 1])
        is_code_candidate = bool(
            re.match(r"^(if|for|while|return|public|private|protected|import|class|new)\b", stripped)
            or re.match(r"^[A-Za-z_$][\w$]*\s*(\.\w+\s*)?\(.*\)\s*;?\s*$", stripped)
            or re.match(r"^[A-Za-z_$][\w$<>,\[\] ]*\s+\w+\s*=", stripped)
            or re.match(r"^\.", stripped)
        )
        has_removal_reason = bool(
            re.search(r"(原因|移除条件|保留|说明|因为|防止|兼容|删除本说明|TODO|FIXME)", stripped + "\n" + context)
        )
        if is_code_candidate and has_removal_reason:
            continue
        if re.match(r"^(TODO|FIXME)\b", stripped):
            if not re.match(r"^(TODO|FIXME)\(Apex Team / [^)]+\):\s*\S", stripped):
                findings.append(
                    Finding("todo-format", rel, line_no, "TODO/FIXME 需为 (Apex Team / 工单号): 可执行下一步")
                )
        if re.search(r"^\s*//\s*(TODO|FIXME)", "//" + comment):
            pass
        # 注释掉的代码候选：交给人工复核，不阻断
        if re.match(r"^(if|for|while|return|public|private|protected|import|class|new)\b", stripped) or re.match(
            r"^[A-Za-z_$][\w$]*\s*(\.\w+\s*)?\(.*\)\s*;?\s*$", stripped
        ):
            if not re.search(r"(原因|移除条件|保留|说明|因为|防止|兼容|删除本说明|TODO|FIXME)", stripped + "\n" + context):
                findings.append(
                    Finding("commented-code", rel, line_no, "疑似无说明的注释代码", "manual")
                )
        # 非技术英文行注释候选
        if re.search(r"[A-Za-z]{4,}", stripped) and not has_cjk(stripped):
            if not re.search(r"^[0-9A-Fa-fxX\s:.,()/+-]+$", stripped) and not re.search(
                r"(https?://|TODO|FIXME|JPEG|WEBP|HEIC|RIFF)", stripped, re.I
            ):
                findings.append(Finding("english-line-comment", rel, line_no, "行注释正文应为中文", "manual"))
    # 5) 过长行注释
    for idx, line in enumerate(source.splitlines(), 1):
        if line.lstrip().startswith("//") and len(line) > 120:
            findings.append(Finding("line-too-long", rel, idx, "行注释超过 120 字符"))
    return findings


def check_type_doc(doc: Javadoc, rel: str, findings: list[Finding]) -> None:
    tags = javadoc_tags(doc.text)
    if "author" not in tags:
        findings.append(Finding("missing-author", rel, doc.start_line, "类型缺少 @author"))
    if "since" not in tags:
        findings.append(Finding("missing-since", rel, doc.start_line, "类型缺少 @since"))
    else:
        since = tags["since"][0].strip()
        if not re.fullmatch(r"\d+\.\d+\.\d+", since):
            findings.append(Finding("invalid-since", rel, doc.start_line, f"@since 不是语义版本：{since}"))
    body = strip_javadoc(doc.text)
    prose = remove_code_blocks(body)
    prose = re.sub(r"(?m)^\s*@\w+.*$", "", prose)
    if re.search(r"[A-Za-z]{4,}", prose) and not has_cjk(prose):
        findings.append(Finding("english-javadoc", rel, doc.start_line, "Javadoc 正文缺少中文"))
    if re.search(r"(\bTODO\b|\bFIXME\b|Add method description|待补充\s*$)", remove_code_blocks(body)) or re.search(
        r"(?m)^\s*\*?\s*@(since|author|version)\s+(\$\{|\d+\.TOKEN_PARTS_COUNT\.)", body
    ):
        findings.append(Finding("placeholder", rel, doc.start_line, "Javadoc 含占位符/模板残留"))


def has_visibility(tokens: list[Token], start: int, allowed: set[str]) -> bool:
    idx, _ = skip_annotations(tokens, start)
    while idx < len(tokens) and tokens[idx].text in JAVA_MODIFIERS:
        if tokens[idx].text in allowed:
            return True
        idx += 1
    return False


def check_type_declarations(
    tokens: list[Token], docs: list[Javadoc], depths: list[int], rel: str, findings: list[Finding]
) -> None:
    doc_targets: set[int] = set()
    for d in docs:
        target, _ = skip_decl_prefix(tokens, d.next_token)
        doc_targets.add(target)
    for idx, tok in enumerate(tokens):
        if tok.text not in TYPE_KEYWORDS or depths[idx] != 0:
            continue
        # 找声明前的可见性修饰符
        j = idx - 1
        mods: set[str] = set()
        while j >= 0 and tokens[j].text in JAVA_MODIFIERS:
            mods.add(tokens[j].text)
            j -= 1
        if not (mods & {"public", "protected"}):
            continue
        if idx not in doc_targets:
            findings.append(Finding("missing-class-doc", rel, tok.line, "public/protected 类型缺少类级 JavaDoc"))


def check_enum_and_constant_docs(tokens: list[Token], docs: list[Javadoc], rel: str, findings: list[Finding]) -> None:
    doc_ends = {d.end_line for d in docs}
    # 枚举常量：在 enum 体内，位于第一个 ; 之前的顶层逗号分隔项
    for i, tok in enumerate(tokens):
        if tok.text != "enum":
            continue
        if i + 1 >= len(tokens):
            continue
        j = i + 2
        # 找 { 
        while j < len(tokens) and tokens[j].text != "{":
            j += 1
        if j >= len(tokens):
            continue
        depth = 1
        k = j + 1
        expect_const = True
        while k < len(tokens) and depth > 0:
            t = tokens[k].text
            if t == "{":
                depth += 1
            elif t == "}":
                depth -= 1
            elif depth == 1 and t == ";":
                break
            elif depth == 1 and t == ",":
                expect_const = True
            elif depth == 1 and expect_const and re.match(r"^[A-Za-z_$][\w$]*$", t):
                # 前一行有 JavaDoc 结束则视为已文档化
                if not any(abs(tokens[k].line - end) <= 2 for end in doc_ends):
                    findings.append(Finding("missing-enum-doc", rel, tokens[k].line, f"枚举常量 {t} 缺少说明"))
                expect_const = False
            k += 1
    # 常量类中的 public static final 字段
    for i, tok in enumerate(tokens):
        if tok.text not in ("class", "interface"):
            continue
        name = tokens[i + 1].text if i + 1 < len(tokens) else ""
        if not re.search(r"Constants?$", name):
            continue
        j = i
        while j < len(tokens) and tokens[j].text != "{":
            j += 1
        if j >= len(tokens):
            continue
        depth = 1
        k = j + 1
        while k < len(tokens) and depth > 0:
            if tokens[k].text == "{":
                depth += 1
            elif tokens[k].text == "}":
                depth -= 1
            if depth == 1 and tokens[k].text in ("public", "protected"):
                # 向后看是否 static final
                window = [x.text for x in tokens[k : k + 6]]
                if "static" in window and "final" in window:
                    if not any(abs(tokens[k].line - end) <= 3 for end in doc_ends):
                        findings.append(Finding("missing-constant-doc", rel, tokens[k].line, "常量缺少说明"))
            k += 1


def check_method_doc(
    doc: Javadoc, method: MethodInfo, rel: str, findings: list[Finding], is_interface: bool = False
) -> None:
    if method.has_override or method.is_accessor or method.is_builder_setter:
        return
    tags = javadoc_tags(doc.text)
    params = tags.get("param", [])
    doc_param_names = [p.split()[0] for p in params if p.split() and not p.startswith("<")]
    if method.is_constructor:
        if method.params and doc_param_names != method.params:
            findings.append(
                Finding("param-mismatch", rel, doc.start_line, f"构造器 @param {doc_param_names} 与签名 {method.params} 不一致")
            )
        return
    if doc_param_names != method.params:
        findings.append(
            Finding("param-mismatch", rel, doc.start_line, f"@param {doc_param_names} 与签名 {method.params} 不一致")
        )
    if is_void_like(method.return_type):
        if is_interface:
            # 接口/抽象方法受 p3c PMD 规则约束，Mono<Void>/void 仍需 @return，避免与构建门禁冲突。
            if "return" not in tags:
                findings.append(Finding("return-missing", rel, doc.start_line, f"{method.name} 返回 {method.return_type} 缺少 @return"))
        elif "return" in tags:
            findings.append(Finding("return-forbidden", rel, doc.start_line, f"{method.name} 返回 {method.return_type} 却写 @return"))
    elif "return" not in tags:
        findings.append(Finding("return-missing", rel, doc.start_line, f"{method.name} 返回 {method.return_type} 缺少 @return"))
    if method.throws:
        throws_tags = tags.get("throws", [])
        documented = {t.split()[0] for t in throws_tags if t.split()}
        for exc in method.throws:
            simple = exc.split(".")[-1]
            if simple not in {d.split(".")[-1] for d in documented} and simple not in ("RuntimeException", "Error"):
                findings.append(Finding("throws-missing", rel, doc.start_line, f"throws {exc} 缺少 @throws"))
    body = strip_javadoc(doc.text)
    prose = remove_code_blocks(body)
    prose = re.sub(r"(?m)^\s*@\w+.*$", "", prose)
    if re.search(r"[A-Za-z]{4,}", prose) and not has_cjk(prose):
        findings.append(Finding("english-javadoc", rel, doc.start_line, "方法 Javadoc 正文缺少中文"))
    if re.search(r"(\bTODO\b|\bFIXME\b|Add method description|待补充\s*$)", remove_code_blocks(body)) or re.search(
        r"(?m)^\s*\*?\s*@(since|author|version)\s+(\$\{|\d+\.TOKEN_PARTS_COUNT\.)", body
    ):
        findings.append(Finding("placeholder", rel, doc.start_line, "方法 Javadoc 含占位符"))


def iter_java_files(root: Path, scope: str) -> Iterable[Path]:
    for path in root.rglob("*.java"):
        parts = set(path.parts)
        if parts & EXCLUDED_DIRS:
            continue
        rel = path.relative_to(root).as_posix()
        if scope == "main" and "/src/main/java/" not in ("/" + rel):
            continue
        if scope == "test" and "/src/test/java/" not in ("/" + rel):
            continue
        yield path


def check_shell_file(path: Path, root: Path) -> list[Finding]:
    rel = path.relative_to(root).as_posix()
    if rel.startswith(SHELL_EXCLUDED_PREFIXES):
        return []
    head = "\n".join(path.read_text(encoding="utf-8", errors="replace").splitlines()[:40])
    findings: list[Finding] = []
    if not re.search(r"(用途|功能|作用|^#\s*\S+\.sh\s*-)", head, re.M):
        findings.append(Finding("shell-header", rel, 1, "Shell 文件头缺少用途说明"))
    if not re.search(r"(用法|Usage|usage)", head):
        findings.append(Finding("shell-header", rel, 1, "Shell 文件头缺少用法/退出码说明"))
    if not re.search(r"(作者|Author|Apex Team)", head):
        findings.append(Finding("shell-header", rel, 1, "Shell 文件头缺少作者"))
    return findings


def main() -> int:
    parser = argparse.ArgumentParser(description="代码注释规范只读审计")
    parser.add_argument("--scope", choices=["main", "test", "shell", "all"], default="all")
    parser.add_argument("--root", default=str(ROOT_DEFAULT))
    parser.add_argument("--no-report", action="store_true")
    args = parser.parse_args()
    root = Path(args.root).resolve()
    findings: list[Finding] = []
    if args.scope in ("main", "test", "all"):
        java_scope = "main" if args.scope in ("main", "all") else "test"
        for path in iter_java_files(root, java_scope):
            findings.extend(check_java_file(path, root, java_scope))
    if args.scope in ("test", "all"):
        # all 时 test 文件只跑坏注释检查，不跑主代码标签检查
        if args.scope == "all":
            for path in iter_java_files(root, "test"):
                findings.extend(check_java_file(path, root, "test"))
    if args.scope in ("shell", "all"):
        for path in root.glob("scripts/**/*.sh"):
            findings.extend(check_shell_file(path, root))
    # 去重
    seen = set()
    unique: list[Finding] = []
    for f in findings:
        key = (f.rule, f.path, f.line, f.message)
        if key not in seen:
            seen.add(key)
            unique.append(f)
    findings = unique
    errors = [f for f in findings if f.severity == "error"]
    manual = [f for f in findings if f.severity != "error"]
    print(f"扫描范围: {args.scope}; 强制违规 {len(errors)} 项; 人工复核 {len(manual)} 项")
    by_rule: dict[str, int] = {}
    for f in findings:
        by_rule[f.rule] = by_rule.get(f.rule, 0) + 1
    for rule, count in sorted(by_rule.items(), key=lambda x: (-x[1], x[0])):
        print(f"  {rule}: {count}")
    for f in findings[:400]:
        print(f"[{f.severity}] {f.rule} {f.path}:{f.line} {f.message}")
    if not args.no_report:
        out_dir = root / "_tmp" / "code-comment-audit"
        out_dir.mkdir(parents=True, exist_ok=True)
        (out_dir / "errors.txt").write_text(
            "\n".join(f"{f.rule}\t{f.path}:{f.line}\t{f.message}" for f in errors) + ("\n" if errors else ""),
            encoding="utf-8",
        )
        (out_dir / "manual.txt").write_text(
            "\n".join(f"{f.rule}\t{f.path}:{f.line}\t{f.message}" for f in manual) + ("\n" if manual else ""),
            encoding="utf-8",
        )
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
