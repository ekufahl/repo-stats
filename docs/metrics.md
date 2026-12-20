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

## Weboberfläche (#6)

- `GET /?repo=…&days=…` zeigt die Kennzahlen eines Repositories als HTML-Seite, z.B.
  `/?repo=spring-projects/spring-boot&days=90`. `repo` darf eine GitHub-URL (`https://github.com/owner/repo`, auch
  `http://`, `www.`, ohne Schema, mit `/`, `.git`, weiteren Pfadteilen, Query oder Fragment) oder `owner/repo` sein.
- Zeitraum zur Auswahl 30, 90 (Standard) oder 365 Tage; über die URL ist jeder Wert von 1 bis 365 möglich.
- Zahlen und Datumsangaben immer im deutschen Format (`0,93`, `17.09.2026`), Datum in UTC.
- Ungültige Eingabe oder ungültiger Zeitraum: 400, unbekanntes Repository: 404, Fehler der GitHub-API: 502, jeweils
  als Seite mit Meldung.

## Fehler beim Zugriff auf GitHub

- Repository nicht gefunden: 404.
- Fehlerantwort von GitHub oder Netzwerkfehler (z.B. Verbindung abgelehnt, Host unbekannt): 502.
- Keine Verbindung innerhalb von `repo-stats.github.connect-timeout` (Standard `5s`) oder Antwort nicht vollständig
  gelesen innerhalb von `repo-stats.github.read-timeout` (Standard `30s`, ab Absenden der Anfrage bis einschließlich
  Body, je Seite der Paginierung): 504. Beide Werte müssen positiv sein.

## Konfiguration

| Property | Standard | Umgebungsvariable |
|---|---|---|
| `repo-stats.github.api-url` | `https://api.github.com` | `REPOSTATS_GITHUB_APIURL` |
| `repo-stats.github.token` | leer (anonyme Anfragen) | `REPOSTATS_GITHUB_TOKEN`, sonst `GITHUB_TOKEN` |
| `repo-stats.github.connect-timeout` | `5s` | `REPOSTATS_GITHUB_CONNECTTIMEOUT` |
| `repo-stats.github.read-timeout` | `30s` | `REPOSTATS_GITHUB_READTIMEOUT` |

Der eigene Präfix verhindert, dass von GitHub Actions gesetzte `GITHUB_*`-Variablen (z.B. `GITHUB_API_URL`) die
Konfiguration ändern. Nur das Token wird bewusst auch aus `GITHUB_TOKEN` gelesen.

## Ergänzende Kennzahlen

- PR-Durchlaufzeit: Öffnen bis Merge
- Zeit bis zum ersten Review
- PR-Größe: geänderte Zeilen
- Durchsatz: gemergte PRs pro Woche

Offene Fragen werden in den jeweiligen Issues geklärt und hier nachgetragen.
