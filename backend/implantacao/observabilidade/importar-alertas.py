#!/usr/bin/env python3
# Grava no Grafana as regras de alertas-grafana.json (README, seção 11) pela API de provisionamento: o grupo inteiro
# de uma vez, criando a pasta se faltar. Regras com uid são sobrescritas; sem uid, criadas.
#
# Uso, com um token de service account (papel Editor) lido sem eco:
#   read -rsp "Token: " GRAFANA_TOKEN; echo; export GRAFANA_TOKEN
#   python3 observabilidade/importar-alertas.py https://<stack>.grafana.net [--simular]
#   unset GRAFANA_TOKEN
#
# O token vai pela variável de ambiente, não pela linha de comando (visível em ps). --simular mostra o que seria
# enviado, sem token nem rede. O cabeçalho X-Disable-Provenance deixa as regras editáveis na interface.
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

ARQUIVO = Path(__file__).with_name("alertas-grafana.json")


def chamar(base, metodo, caminho, corpo=None):
    pedido = urllib.request.Request(
        base + caminho,
        method=metodo,
        data=None if corpo is None else json.dumps(corpo).encode(),
        headers={
            "Authorization": "Bearer " + os.environ["GRAFANA_TOKEN"],
            "Content-Type": "application/json",
            "X-Disable-Provenance": "true",
        },
    )
    try:
        with urllib.request.urlopen(pedido, timeout=30) as resposta:
            return json.loads(resposta.read() or b"null")
    except urllib.error.HTTPError as erro:
        sys.exit(f"{metodo} {caminho}: HTTP {erro.code} {erro.read().decode(errors='replace')[:500]}")


def pasta(base, titulo):
    for p in chamar(base, "GET", "/api/folders?limit=1000"):
        if p["title"] == titulo:
            return p["uid"]
    return chamar(base, "POST", "/api/folders", {"title": titulo})["uid"]


def grupo_da_api(grupo, uid_pasta):
    # O formato de exportação (o do arquivo) e o da API diferem nos nomes de alguns campos.
    regras = []
    for r in grupo["rules"]:
        regra = {
            "title": r["title"].strip(),
            "condition": r["condition"],
            "data": r["data"],
            "noDataState": r["noDataState"],
            "execErrState": r["execErrState"],
            "for": r["for"],
            "keep_firing_for": r.get("keepFiringFor", "0s"),
            "annotations": r.get("annotations", {}),
            "labels": r.get("labels", {}),
            "isPaused": r.get("isPaused", False),
            "notification_settings": r.get("notification_settings"),
            "folderUID": uid_pasta,
            "ruleGroup": grupo["name"],
            "orgID": grupo.get("orgId", 1),
        }
        if r.get("uid"):
            regra["uid"] = r["uid"]
        regras.append(regra)
    segundos = int(grupo["interval"].rstrip("m")) * 60 if grupo["interval"].endswith("m") else int(grupo["interval"].rstrip("s"))
    return {"title": grupo["name"], "folderUid": uid_pasta, "interval": segundos, "rules": regras}


def main():
    if len(sys.argv) < 2:
        sys.exit("uso: importar-alertas.py https://<stack>.grafana.net [--simular]")
    base = sys.argv[1].rstrip("/")
    grupo = json.loads(ARQUIVO.read_text(encoding="utf-8"))["groups"][0]

    if "--simular" in sys.argv:
        corpo = grupo_da_api(grupo, "<uid da pasta>")
        print(json.dumps(corpo, ensure_ascii=False, indent=2))
        return
    if not os.environ.get("GRAFANA_TOKEN"):
        sys.exit("defina GRAFANA_TOKEN (veja o uso no topo do arquivo)")

    uid_pasta = pasta(base, grupo["folder"])
    corpo = grupo_da_api(grupo, uid_pasta)
    caminho = f"/api/v1/provisioning/folder/{uid_pasta}/rule-groups/{urllib.parse.quote(grupo['name'])}"
    resposta = chamar(base, "PUT", caminho, corpo)
    for r in resposta.get("rules", []):
        print(f"ok  {r['title']}  (uid {r['uid']})")


if __name__ == "__main__":
    main()
