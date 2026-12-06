#!/usr/bin/env python3
"""Validate a Mnemosyne course package before importing it.

Usage:
    python3 tools/validate_package.py curso.mnemosyne
    python3 tools/validate_package.py course.json

Checks the JSON against docs/schema/mnemosyne-course-1.0.schema.json (requires the
`jsonschema` package) and repeats the main cross-reference checks the app performs:
unique IDs, references to sources, lessons and cards, one correct option in
single-choice questions, and images present in the package.

The app remains the authority: it also enforces size limits, decompression limits,
image header checks and path-data parsing. This tool exists so that an author (or the
AI producing the course) can catch most mistakes without a phone at hand.

Exit status: 0 = valid, 1 = errors found, 2 = could not read the input.
"""
from __future__ import annotations

import json
import sys
import zipfile
from pathlib import Path, PurePosixPath

SCHEMA = Path(__file__).resolve().parent.parent / "docs" / "schema" / "mnemosyne-course-1.0.schema.json"
MAX_JSON_BYTES = 12 * 1024 * 1024


def load(path: Path) -> tuple[dict, set[str]]:
    """Returns the parsed course.json and the set of asset paths in the package."""
    if zipfile.is_zipfile(path):
        with zipfile.ZipFile(path) as z:
            names = [n for n in z.namelist() if not n.endswith("/")]
            prefix = ""
            if "course.json" not in names:
                roots = {n.split("/", 1)[0] for n in names}
                if len(roots) == 1 and f"{next(iter(roots))}/course.json" in names:
                    prefix = next(iter(roots)) + "/"
                else:
                    raise ValueError("course.json não encontrado na raiz do pacote.")
            info = z.getinfo(prefix + "course.json")
            if info.file_size > MAX_JSON_BYTES:
                raise ValueError("course.json maior que 12 MB.")
            data = json.loads(z.read(info).decode("utf-8"))
            assets = set()
            for n in names:
                rel = n[len(prefix):] if n.startswith(prefix) else n
                p = PurePosixPath(rel)
                if rel.startswith("assets/") and ".." not in p.parts:
                    assets.add(rel)
            return data, assets
    text = path.read_text(encoding="utf-8")
    return json.loads(text), set()


def semantic_errors(c: dict, assets: set[str] | None, warnings: list[str]) -> list[str]:
    errors: list[str] = []
    source_ids = [s["id"] for s in c.get("sources", [])]
    lessons = [(mi, li, l) for mi, m in enumerate(c.get("modules", [])) for li, l in enumerate(m.get("lessons", []))]
    lesson_ids = [l["id"] for _, _, l in lessons]
    card_ids = [card["id"] for _, _, l in lessons for card in l.get("cards", [])]

    def dupes(ids: list[str], what: str) -> None:
        seen = set()
        for i in ids:
            if i in seen:
                errors.append(f"Identificador de {what} repetido: {i!r}.")
            seen.add(i)

    dupes([m["id"] for m in c.get("modules", [])], "módulo")
    dupes(lesson_ids, "aula")
    dupes(card_ids, "cartão")
    dupes([f["id"] for f in c.get("flashcards", [])], "flashcard")
    dupes(source_ids, "referência")

    def check_sources(ids, where):
        for s in ids or []:
            if s not in source_ids:
                errors.append(f"{where}: referência inexistente {s!r}.")

    def check_blocks(blocks, where):
        for bi, b in enumerate(blocks or []):
            if b.get("type") == "image" and assets is not None and b.get("src") not in assets:
                errors.append(f"{where}.blocks[{bi}]: imagem {b.get('src')!r} não está no pacote.")
            if b.get("type") == "quote" and b.get("sourceId"):
                check_sources([b["sourceId"]], f"{where}.blocks[{bi}]")

    for mi, li, lesson in lessons:
        for ci, card in enumerate(lesson.get("cards", [])):
            where = f"$.modules[{mi}].lessons[{li}].cards[{ci}] ({card.get('id')})"
            check_sources(card.get("sourceIds"), where)
            check_blocks(card.get("blocks"), where)
            check_blocks(card.get("context"), where)
            t = card.get("type")
            if t in ("single_choice", "multiple_choice"):
                correct = sum(1 for o in card.get("options", []) if o.get("correct"))
                if t == "single_choice" and correct != 1:
                    errors.append(f"{where}: escolha única precisa de exatamente uma opção correta; há {correct}.")
                if t == "multiple_choice" and correct == 0:
                    errors.append(f"{where}: múltipla escolha precisa de pelo menos uma opção correta.")
            if card.get("reviewCardId") and card["reviewCardId"] not in card_ids:
                warnings.append(f"{where}: reviewCardId aponta para cartão inexistente (o app ignora o link).")
    for fi, f in enumerate(c.get("flashcards", [])):
        if f.get("lessonId") and f["lessonId"] not in lesson_ids:
            errors.append(f"$.flashcards[{fi}]: lessonId {f['lessonId']!r} não existe.")
        check_sources(f.get("sourceIds"), f"$.flashcards[{fi}]")
    cover = (c.get("cover") or {}).get("image")
    if cover and assets is not None and cover not in assets:
        errors.append(f"$.cover.image: {cover!r} não está no pacote.")
    return errors


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        print(__doc__)
        return 2
    path = Path(argv[1])
    try:
        course, assets = load(path)
    except (OSError, ValueError, json.JSONDecodeError, zipfile.BadZipFile) as e:
        print(f"Não foi possível ler {path}: {e}")
        return 2
    is_zip = zipfile.is_zipfile(path)

    errors: list[str] = []
    try:
        import jsonschema  # type: ignore
        schema = json.loads(SCHEMA.read_text(encoding="utf-8"))
        validator = jsonschema.Draft202012Validator(schema)
        for err in sorted(validator.iter_errors(course), key=lambda e: list(e.absolute_path)):
            # In a tagged union ("type"/"kind"/"shape"), report the error of the branch whose
            # tag matched instead of "is not valid under any of the given schemas".
            while err.validator == "oneOf" and err.context:
                branches: dict[int, list] = {}
                for sub in err.context:
                    branches.setdefault(sub.relative_schema_path[0], []).append(sub)
                matching = [errs for errs in branches.values() if not any(e.validator == "const" for e in errs)]
                if len(matching) != 1:
                    break
                err = jsonschema.exceptions.best_match(matching[0])
            where = "$" + "".join(f"[{p}]" if isinstance(p, int) else f".{p}" for p in err.absolute_path)
            message = err.message[:300]
            if err.validator == "oneOf" and isinstance(err.instance, dict):
                tag = next((k for k in ("type", "kind", "shape") if k in err.instance), None)
                message = f"valor desconhecido de {tag!r}: {err.instance.get(tag)!r}" if tag else "objeto sem 'type', 'kind' ou 'shape'"
            errors.append(f"{where}: {message}")
    except ImportError:
        print("Aviso: pacote 'jsonschema' ausente; apenas as verificações de referências serão feitas.")
        print("        Instale com: pip install jsonschema")

    warnings: list[str] = []
    errors += semantic_errors(course, assets if is_zip else None, warnings)
    for w in warnings:
        print("Aviso:", w)
    if errors:
        print(f"{len(errors)} problema(s) encontrado(s):")
        for e in errors:
            print(" -", e)
        return 1
    lessons = sum(len(m.get("lessons", [])) for m in course.get("modules", []))
    print(f"OK: {course.get('title')!r} — {lessons} aula(s), {len(course.get('flashcards', []))} flashcard(s).")
    if not is_zip:
        print("(course.json sem pacote: imagens não foram verificadas.)")
    print("Lembrete: validação estrutural não garante que o conteúdo esteja correto.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
