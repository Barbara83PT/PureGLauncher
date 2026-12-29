#!/usr/bin/env python3
"""Ferramenta de manutenção e sincronização i18n para todos os locales oficiais Android TV / Google TV."""

from __future__ import annotations

import argparse
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Dict, List, Set, Tuple

# Lista completa dos 43 locales oficiais suportados pelo Android TV / Google TV
# (BCP-47 tag -> nome da pasta Android values-*)
ANDROID_TV_OFFICIAL_LOCALES: List[Tuple[str, str]] = [
    ("en", "values"),
    ("pt-PT", "values-pt-rPT"),
    ("pt-BR", "values-pt-rBR"),
    ("es-ES", "values-es-rES"),
    ("es-419", "values-b+es+419"),
    ("fr-FR", "values-fr-rFR"),
    ("fr-CA", "values-fr-rCA"),
    ("de-DE", "values-de-rDE"),
    ("it-IT", "values-it-rIT"),
    ("nl-NL", "values-nl-rNL"),
    ("pl-PL", "values-pl-rPL"),
    ("ro-RO", "values-ro-rRO"),
    ("cs-CZ", "values-cs-rCZ"),
    ("sk-SK", "values-sk-rSK"),
    ("hu-HU", "values-hu-rHU"),
    ("uk-UA", "values-uk-rUA"),
    ("ru-RU", "values-ru-rRU"),
    ("tr-TR", "values-tr-rTR"),
    ("el-GR", "values-el-rGR"),
    ("sv-SE", "values-sv-rSE"),
    ("da-DK", "values-da-rDK"),
    ("nb-NO", "values-nb-rNO"),
    ("fi-FI", "values-fi-rFI"),
    ("ja-JP", "values-ja-rJP"),
    ("ko-KR", "values-ko-rKR"),
    ("zh-CN", "values-zh-rCN"),
    ("zh-TW", "values-zh-rTW"),
    ("zh-HK", "values-zh-rHK"),
    ("hi-IN", "values-hi-rIN"),
    ("ta-IN", "values-ta-rIN"),
    ("te-IN", "values-te-rIN"),
    ("th-TH", "values-th-rTH"),
    ("vi-VN", "values-vi-rVN"),
    ("id-ID", "values-id-rID"),
    ("ms-MY", "values-ms-rMY"),
    ("ar", "values-ar"),
    ("he-IL", "values-he-rIL"),
    ("fa-IR", "values-fa-rIR"),
    ("bn-BD", "values-bn-rBD"),
    ("kn-IN", "values-kn-rIN"),
    ("ml-IN", "values-ml-rIN"),
    ("mr-IN", "values-mr-rIN"),
    ("pa-IN", "values-pa-rIN"),
]

FORMAT_SPEC_REGEX = re.compile(r"%(?:\d+\$)?[sdfox]")

# Chaves cujos valores são marcas próprias, formatos técnicos ou URLs universais
UNIVERSAL_KEYS: Set[str] = {
    "app_name",
    "app_version_badge_format",
    "apps_cat_sideload",
    "apps_sort_az",
    "apps_tab_play_store",
    "apps_tab_sideload",
    "apps_tab_with_count",
    "companion_dialog_title",
    "edition_github",
    "now_playing_source_format",
    "personal_message_url_input_placeholder",
    "settings_acc_debloat_title",
    "settings_icon_shape_banner",
    "settings_icon_shape_squircle",
    "settings_menu_theme_google_tv",
    "settings_menu_theme_liquid_glass",
    "settings_menu_theme_nothing_os",
    "settings_static_wp_brand",
    "top_bar_vpn_label",
    "updater_step_verify",
    "watch_next_episode_format",
    "weather_temp_format",
}

# Valores curtos universais/internacionais que coincidem legitimamente entre idiomas
UNIVERSAL_VALUES: Set[str] = {
    "OK",
    "Auto",
    "Simkl",
    "GitHub",
    "PureG",
    "VPN",
    "SHA-256",
    "16:9",
    "A–Z",
    "Sideload",
    "Euro",
    "Normal",
    "Manual",
    "Streaming & TV",
    "App:",
    "TV / Input",
}

# Cognatos ortográficos legítimos idênticos a pt-PT em línguas irmãs (nunca aplicável a outros idiomas)
_ES_PT_COGNATES: Set[str] = {
    "Abrir",
    "Abrir PureG Clean Debloat",
    "Instalar PureG Clean Debloat",
    "Animado",
    "Anterior",
    "Atmosférico (Glass)",
    "Automático",
    "Bloqueado",
    "Cancelar",
    "Compacta",
    "Completa (PureG Clean Debloat)",
    "Continuar · %1$d%%",
    "D-PAD ↑↓ navegar",
    "Desagrupar",
    "Desinstalar",
    "Dólar",
    "Equilibrada",
    "Equilibrado",
    "Estático",
    "Fina",
    "Foto personalizada aplicada",
    "Grande",
    "Idioma",
    "Instalar",
    "Mover",
    "Música",
    "Nublado",
    "Ocultar",
    "Primavera",
    "Próximas horas",
    "Póster (2:3)",
    "Redondo",
    "SHA-256 verificado",
    "Sistema",
    "T%1$s · E%2$s",
    "Todas",
    "★ Favorito / Streamer 4K",
    "%1$d%% iluminada",
}

PT_COGNATE_ALLOWLIST: Dict[str, Set[str]] = {
    "values-es-rES": _ES_PT_COGNATES,
    "values-b+es+419": _ES_PT_COGNATES,
    "values-it-rIT": {
        "Categoria",
        "Completa (PureG Clean Debloat)",
        "Grande",
        "Inverno",
        "Neve",
        "Pausa",
        "Primavera",
        "Sistema",
    },
    "values-fr-rFR": {"Grande", "Subtil"},
    "values-fr-rCA": {"Grande", "Subtil"},
    "values-ro-rRO": {"Anterior", "Subtil"},
    "values-da-rDK": {"Subtil"},
    "values-nb-rNO": {"Subtil"},
    "values-sv-rSE": {"Pausa", "Subtil"},
    "values-pl-rPL": {"Menu / Lista"},
}

# Cognatos legítimos idênticos a EN em idiomas europeus específicos
_FR_EN_COGNATES: Set[str] = {
    "Applications",
    "Dollar",
    "Fine",
    "Guide / EPG",
    "Long",
    "Mobile",
    "Pause",
    "Services",
    "Source",
    "Surprise",
    "Version",
}

EN_COGNATE_ALLOWLIST: Dict[str, Set[str]] = {
    "values-de-rDE": {
        "Apps",
        "Details: %1$s",
        "Dollar",
        "Pause",
        "System",
        "Tools",
        "Version",
        "Winter",
    },
    "values-nl-rNL": {
        "Apps",
        "Compact",
        "ContentResolver: %1$d items (watch_next=%2$d, preview=%3$d)",
        "Details: %1$s",
        "Dollar",
        "Games",
        "Home",
        "Later",
        "Storm",
        "Winter",
    },
    "values-fr-rFR": _FR_EN_COGNATES,
    "values-fr-rCA": _FR_EN_COGNATES,
    "values-da-rDK": {"Apps", "Dollar", "Download", "Pause", "Storm", "System", "Version"},
    "values-nb-rNO": {"Dollar", "Full (PureG Clean Debloat)", "Pause", "Storm", "System"},
    "values-sv-rSE": {"Dollar", "Guide / EPG", "Storm", "System", "Version"},
    "values-it-rIT": {"Home", "Mobile"},
    "values-es-rES": {"Apps"},
    "values-b+es+419": {"Apps"},
    "values-pt-rBR": {"Apps"},
    "values-pl-rPL": {"System"},
    "values-ro-rRO": {"Static"},
}

# Exceções legítimas de ordem de placeholders por idioma/locale (gramática natural).
# Se um locale precisar realmente de inverter placeholders numéricos, adicionar a chave aqui
# em vez de desativar a verificação global de ordem posicional.
POSITIONAL_ORDER_ALLOWLIST: Dict[str, Set[str]] = {}


def parse_strings_xml_with_attrs(path: Path) -> Tuple[Dict[str, str], Dict[str, Dict[str, str]]]:
    tree = ET.parse(path)
    root = tree.getroot()
    if root.tag != "resources":
        raise ValueError(f"Raiz inválida em {path}: {root.tag}")
    entries: Dict[str, str] = {}
    attrs_map: Dict[str, Dict[str, str]] = {}
    for elem in root.findall("string"):
        name = elem.attrib.get("name", "").strip()
        if not name:
            raise ValueError(f"Entrada <string> sem atributo name em {path}")
        if name in entries:
            raise ValueError(f"Chave duplicada '{name}' em {path}")
        text = "".join(elem.itertext())
        entries[name] = text
        extra_attrs = {k: v for k, v in elem.attrib.items() if k != "name"}
        if extra_attrs:
            attrs_map[name] = extra_attrs
    return entries, attrs_map


def parse_strings_xml(path: Path) -> Dict[str, str]:
    entries, _ = parse_strings_xml_with_attrs(path)
    return entries


def extract_format_specs(value: str) -> List[str]:
    """Devolve os placeholders pela ordem em que aparecem (preserva posição)."""
    return FORMAT_SPEC_REGEX.findall(value)


def write_strings_xml(
    path: Path,
    ordered_keys: List[str],
    values: Dict[str, str],
    attrs_map: Dict[str, Dict[str, str]] | None = None,
) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    root = ET.Element("resources")
    for key in ordered_keys:
        if key not in values:
            continue
        el_attrs = {"name": key}
        if attrs_map and key in attrs_map:
            el_attrs.update(attrs_map[key])
        el = ET.SubElement(root, "string", el_attrs)
        el.text = values[key]
    ET.indent(root, space="    ")
    xml_bytes = ET.tostring(root, encoding="utf-8", xml_declaration=True)
    path.write_bytes(xml_bytes + b"\n")


def check_resource_set(res_dir: Path, filename: str) -> List[str]:
    errors: List[str] = []
    base_file = res_dir / "values" / filename
    if not base_file.is_file():
        return [f"Ficheiro base em falta: {base_file}"]

    base_entries, base_attrs = parse_strings_xml_with_attrs(base_file)
    base_keys = set(base_entries.keys())
    non_translatable = {
        k for k, attrs in base_attrs.items() if attrs.get("translatable") == "false"
    }

    pt_pt_file = res_dir / "values-pt-rPT" / filename
    pt_pt_entries: Dict[str, str] = (
        parse_strings_xml(pt_pt_file) if pt_pt_file.is_file() else {}
    )

    for values_dir in sorted(res_dir.glob("values-*")):
        if not values_dir.is_dir():
            continue
        target_file = values_dir / filename
        if not target_file.is_file():
            continue
        folder_name = values_dir.name
        try:
            target_entries, _ = parse_strings_xml_with_attrs(target_file)
        except Exception as exc:
            errors.append(str(exc))
            continue

        target_keys = set(target_entries.keys())
        missing = sorted(base_keys - target_keys)
        extra = sorted(target_keys - base_keys)
        if missing:
            errors.append(f"{target_file}: chaves em falta: {missing}")
        if extra:
            errors.append(f"{target_file}: chaves extra: {extra}")

        is_pt_locale = folder_name.startswith("values-pt")
        pt_allowed_values = PT_COGNATE_ALLOWLIST.get(folder_name, set())
        en_allowed_values = EN_COGNATE_ALLOWLIST.get(folder_name, set())

        for key in sorted(base_keys & target_keys):
            val = target_entries[key]
            if not val.strip():
                errors.append(f"{target_file}: valor vazio para '{key}'")
                continue
            base_val = base_entries[key]
            base_specs = extract_format_specs(base_val)
            target_specs = extract_format_specs(val)
            if sorted(base_specs) != sorted(target_specs):
                errors.append(
                    f"{target_file}: placeholders incompatíveis em '{key}' "
                    f"(esperado {base_specs}, encontrado {target_specs})",
                )
            elif base_specs != target_specs and key not in POSITIONAL_ORDER_ALLOWLIST.get(
                folder_name,
                set(),
            ):
                errors.append(
                    f"{target_file}: ordem posicional dos placeholders incompatível em '{key}' "
                    f"(esperado {base_specs}, encontrado {target_specs})",
                )

            if key in non_translatable or key in UNIVERSAL_KEYS or val in UNIVERSAL_VALUES:
                continue

            # Guarda anti-vazamento PT: falha se um locale não-PT repetir texto de values-pt-rPT
            if not is_pt_locale and key in pt_pt_entries:
                pt_val = pt_pt_entries[key]
                if val == pt_val and val != base_val and val not in pt_allowed_values:
                    errors.append(
                        f"{target_file}: possível vazamento em Português em '{key}' "
                        f"(valor idêntico a values-pt-rPT: {val!r})",
                    )

            # Guarda anti-EN por traduzir: falha se um locale não-EN copiar o texto de values/strings.xml
            if val == base_val and val not in en_allowed_values:
                errors.append(
                    f"{target_file}: chave traduzível idêntica a EN em '{key}' "
                    f"(valor: {val!r})",
                )
    return errors


def scaffold_all(
    base_res_dir: Path,
    target_res_dir: Path,
    filename: str,
    prune: bool,
    update_locales_config: bool,
) -> int:
    base_file = base_res_dir / "values" / filename
    base_entries, base_attrs = parse_strings_xml_with_attrs(base_file)
    ordered_keys = list(base_entries.keys())

    count = 0
    for _, folder_name in ANDROID_TV_OFFICIAL_LOCALES:
        target_file = target_res_dir / folder_name / filename
        existing: Dict[str, str] = {}
        source_existing = base_res_dir / folder_name / filename
        if target_file.is_file():
            existing = parse_strings_xml(target_file)
        elif source_existing.is_file():
            existing = parse_strings_xml(source_existing)

        # Preserva os ficheiros base já curados quando a paridade de chaves está intacta
        if (
            folder_name in ("values", "values-pt-rPT")
            and base_res_dir == target_res_dir
            and target_file.is_file()
            and set(existing.keys()) == set(ordered_keys)
        ):
            count += 1
            continue

        merged: Dict[str, str] = {}
        for key in ordered_keys:
            merged[key] = existing.get(key, base_entries[key])

        if not prune:
            for key, val in existing.items():
                if key not in merged:
                    merged[key] = val

        all_keys = ordered_keys + [k for k in merged.keys() if k not in base_entries]
        write_strings_xml(target_file, all_keys, merged, base_attrs)
        count += 1

    if update_locales_config:
        config_path = target_res_dir / "xml" / "locales_config.xml"
        config_path.parent.mkdir(parents=True, exist_ok=True)
        root = ET.Element("locale-config", {"xmlns:android": "http://schemas.android.com/apk/res/android"})
        for tag, _ in ANDROID_TV_OFFICIAL_LOCALES:
            ET.SubElement(root, "locale", {"android:name": tag})
        ET.indent(root, space="    ")
        config_path.write_bytes(ET.tostring(root, encoding="utf-8", xml_declaration=True) + b"\n")

    return count


def main() -> int:
    root_dir = Path(__file__).resolve().parent.parent
    parser = argparse.ArgumentParser(
        description="Valida e gera ficheiros strings.xml para os locales oficiais Android TV / Google TV.",
    )
    parser.add_argument("--check", action="store_true", help="Verifica paridade XML em main")
    parser.add_argument("--scaffold-all", action="store_true", help="Gera/atualiza todos os 43 locales")
    parser.add_argument("--prune", action="store_true", help="Remove chaves obsoletas ao sincronizar")
    parser.add_argument(
        "--update-locales-config",
        action="store_true",
        help="Atualiza xml/locales_config.xml com os 43 locales oficiais",
    )
    parser.add_argument("--res-dir", type=Path, default=None, help="Diretório res de destino")
    parser.add_argument("--base-dir", type=Path, default=None, help="Diretório res de origem")
    parser.add_argument("--export-catalog", type=Path, default=None, help="Exporta strings base para JSON")
    parser.add_argument("--import-translations", type=Path, default=None, help="Importa JSON de traduções")
    args = parser.parse_args()

    main_res = root_dir / "app" / "src" / "main" / "res"

    if args.export_catalog is not None:
        catalog = {
            "main": parse_strings_xml(main_res / "values" / "strings.xml"),
            "locales": [{"tag": t, "folder": f} for t, f in ANDROID_TV_OFFICIAL_LOCALES],
        }
        args.export_catalog.write_text(json.dumps(catalog, indent=2, ensure_ascii=False), encoding="utf-8")
        print(f"Catálogo exportado para {args.export_catalog}")
        return 0

    if args.import_translations is not None:
        payload = json.loads(args.import_translations.read_text(encoding="utf-8"))
        folder_map = dict(ANDROID_TV_OFFICIAL_LOCALES)
        for tag, translations in payload.get("translations", {}).items():
            folder = folder_map.get(tag)
            if not folder:
                continue
            section_map = translations.get("main")
            if not section_map:
                continue
            base_entries, base_attrs = parse_strings_xml_with_attrs(main_res / "values" / "strings.xml")
            target_file = main_res / folder / "strings.xml"
            existing = parse_strings_xml(target_file) if target_file.is_file() else dict(base_entries)
            for k, v in section_map.items():
                if k in base_entries and isinstance(v, str) and v.strip():
                    existing[k] = v
            write_strings_xml(target_file, list(base_entries.keys()), existing, base_attrs)
        print("Traduções importadas com sucesso.")
        return 0

    if args.scaffold_all:
        if args.res_dir is not None:
            base_dir = args.base_dir or args.res_dir
            generated = scaffold_all(
                base_res_dir=base_dir,
                target_res_dir=args.res_dir,
                filename="strings.xml",
                prune=args.prune,
                update_locales_config=args.update_locales_config,
            )
            print(f"Gerados {generated} ficheiros de idioma em {args.res_dir}.")
        else:
            c1 = scaffold_all(
                base_res_dir=main_res,
                target_res_dir=main_res,
                filename="strings.xml",
                prune=args.prune,
                update_locales_config=args.update_locales_config,
            )
            print(f"Sincronizados {c1} locales em main.")
        return 0

    # Por defeito (--check ou sem flags): executa verificação de paridade
    all_errors = check_resource_set(main_res, "strings.xml")
    if all_errors:
        for err in all_errors:
            print(f"ERRO: {err}", file=sys.stderr)
        return 1

    print(
        f"OK: paridade verificada ({len(ANDROID_TV_OFFICIAL_LOCALES)} locales Android TV no catálogo).",
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
