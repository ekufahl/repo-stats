# Metriken

Alle Metriken werden für ein Repository und einen Zeitraum berechnet (Standard: die letzten 90 Tage, UTC).

## DORA

| Metrik | Definition in diesem Projekt | Datenquelle |
|---|---|---|
| Deployment Frequency | Anzahl Deployments pro Zeitraum, zusätzlich pro Woche | GitHub Releases (Standard); später konfigurierbar: Deployments-API oder Workflow-Runs |
| Lead Time for Changes | Median der Zeit vom ersten Commit eines gemergten PR bis zum ersten Deployment, das ihn enthält | Pull Requests, Commits, Releases |
| Change Failure Rate | Anteil der Deployments, auf die eine Korrektur folgt (Revert, Hotfix-Release oder Issue mit Label `incident`) | Releases, PRs, Issues |
| Failed Deployment Recovery Time | Median der Zeit vom fehlerhaften Deployment bis zum Deployment, das es behebt | wie Change Failure Rate |

### Deployment Frequency (umgesetzt, #1)

- Endpunkt: `GET /api/repos/{owner}/{repo}/dora/deployment-frequency?days=90` (`days` 1 bis 365; fehlt `days` oder ist es leer, gilt 90; andere ungültige Werte liefern 400).
- Zeitraum `[to - days, to)`, `to` = jetzt in UTC (auf Sekunden gekürzt).
- Als Deployment zählt ein Release mit `published_at` im Zeitraum; Entwürfe und Vorabversionen zählen nicht.
- `deploymentsPerWeek = deployments / (days / 7)`, auf zwei Nachkommastellen gerundet (HALF_UP).

## Fehler beim Zugriff auf GitHub

- Repository nicht gefunden: 404.
- Fehlerantwort von GitHub oder Netzwerkfehler (z.B. Verbindung abgelehnt, Host unbekannt): 502.
- Keine Verbindung innerhalb von `github.connect-timeout` (Standard `5s`) oder Antwort nicht vollständig gelesen
  innerhalb von `github.read-timeout` (Standard `30s`, ab Absenden der Anfrage bis einschließlich Body, je Seite der
  Paginierung): 504. Überschreibbar z.B. über `GITHUB_CONNECTTIMEOUT` und `GITHUB_READTIMEOUT`; beide Werte müssen
  positiv sein.

## Ergänzende Kennzahlen

- PR-Durchlaufzeit: Öffnen bis Merge
- Zeit bis zum ersten Review
- PR-Größe: geänderte Zeilen
- Durchsatz: gemergte PRs pro Woche

Offene Fragen werden in den jeweiligen Issues geklärt und hier nachgetragen.
