#!/usr/bin/env python3
"""Keeps the tutorials' English text (Ponder) in assets/immersive_smithing/lang/en_us.json.

Ponder reads scene text only from language files. The text itself is written in the storyboards
(src/main/java/.../client/compat/ponder/), and the client pack test exports Ponder's English map for this mod to
run/packtest/ponder_lang_en_us.json (SmithingPonder.exportLang). This tool compares that export with en_us.json:

  python3 tools/ponder_lang.py [export.json]           check (the default): every exported line present and equal,
                                                       no stale tutorial lines left (read-only)
  python3 tools/ponder_lang.py [export.json] --write   merge: add and update the exported lines, drop stale ones

Tutorial lines are the keys starting with "immersive_smithing.ponder."; nothing else in the file is touched. Other
languages fall back to English for any tutorial line they do not translate.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LANG = ROOT / 'src/main/resources/assets/immersive_smithing/lang/en_us.json'
DEFAULT_EXPORT = ROOT / 'run/packtest/ponder_lang_en_us.json'
PREFIX = 'immersive_smithing.ponder.'


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    write = '--write' in sys.argv[1:]
    export_path = Path(args[0]) if args else DEFAULT_EXPORT
    if not export_path.exists():
        print(f'No export at {export_path}: run the client pack test (./gradlew runClient -PsmokeTest) first')
        return 2
    exported = json.loads(export_path.read_text(encoding='utf-8'))
    foreign = [k for k in exported if not k.startswith(PREFIX)]
    if foreign:
        print('The export has keys outside ' + PREFIX + ': ' + ', '.join(sorted(foreign)[:10]))
        return 1
    current = json.loads(LANG.read_text(encoding='utf-8'))
    missing = sorted(k for k in exported if k not in current)
    changed = sorted(k for k in exported if k in current and current[k] != exported[k])
    stale = sorted(k for k in current if k.startswith(PREFIX) and k not in exported)
    if write:
        merged = {k: v for k, v in current.items() if not (k.startswith(PREFIX) and k not in exported)}
        for k in sorted(exported):
            merged[k] = exported[k]
        LANG.write_text(json.dumps(merged, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
        print(f'{len(exported)} tutorial lines: {len(missing)} added, {len(changed)} updated, {len(stale)} stale removed')
        return 0
    if missing or changed or stale:
        print(f'Tutorial text differs from the export ({len(missing)} missing, {len(changed)} changed, {len(stale)} stale); run with --write')
        for k in (missing + changed + stale)[:20]:
            print('  ' + k)
        return 1
    print(f'{len(exported)} tutorial lines match the export')
    return 0


if __name__ == '__main__':
    sys.exit(main())
