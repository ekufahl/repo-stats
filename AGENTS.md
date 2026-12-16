# repo-stats – Anleitung für Coding-Agenten

Spring-Boot-Service (Java 25, Spring Boot 4, Maven), der die Daten eines GitHub-Repositories über die
GitHub-API liest und daraus Statistiken und DORA-Metriken berechnet.

## Befehle

- Bauen und alle Tests: `./mvnw -B verify`
- Nur Tests: `./mvnw -B test`
- Anwendung starten: `./mvnw spring-boot:run` (Port 8080)

`JAVA_HOME` muss auf ein JDK 25 zeigen (lokal: `/opt/homebrew/opt/openjdk@25`).

## Arbeitsablauf

Jede Änderung beginnt mit einem GitHub-Issue (Spezifikation mit Akzeptanzkriterien) und endet mit einem Pull Request.

1. Issue lesen: `gh issue view <nr>`. Unklare Akzeptanzkriterien als Frage zurückmelden statt raten.
2. Branch von aktuellem `main` anlegen: `<nr>-<kurzer-name>`, z.B. `3-deployment-frequency`.
3. Umsetzen, mit Tests für jedes Akzeptanzkriterium.
4. `./mvnw -B verify` muss grün sein, bevor committet wird.
5. Kleine, sinnvolle Commits; Commit-Nachrichten auf Englisch im Imperativ.
6. Branch pushen und PR öffnen: `gh pr create --fill`, im Text `Closes #<nr>` und eine kurze Beschreibung, wie die
   Akzeptanzkriterien erfüllt und getestet sind.
7. Auf Reviews antworten: Zu jedem Punkt kurz begründen, warum er übernommen wird oder nicht. Abwägungen (z.B. neue
   Abhängigkeiten, Mehraufwand) ausdrücklich nennen. Bei Widerspruch begründen statt stillschweigend umsetzen.
8. Kommentare an Codezeilen (Review-Threads) im jeweiligen Thread beantworten: umgesetzt mit Commit-Hash oder
   begründet abgelehnt. Threads nicht selbst auflösen; das macht der Reviewer bzw. der Mensch, der merged.
   `gh pr view --comments` zeigt Zeilenkommentare nicht vollständig, deshalb über die API:
   - lesen: `gh api repos/{owner}/{repo}/pulls/<nr>/comments`
   - antworten: `gh api repos/{owner}/{repo}/pulls/<nr>/comments/<comment-id>/replies -f body='…'`

Niemals:
- direkt auf `main` committen oder pushen
- einen PR mergen (das macht ein Mensch)
- Review-Threads auflösen (das macht der Reviewer bzw. der Mensch, der merged)
- Tests abschwächen, auskommentieren oder überspringen, um den Build grün zu bekommen
- Secrets oder Tokens in Code, Tests oder Logs schreiben

## Code-Konventionen

- Paket `de.kufahl.repostats`, Unterpakete nach Fachlichkeit (z.B. `github`, `dora`), nicht nach Schicht.
- Constructor Injection, keine Field Injection, kein Lombok.
- Records für unveränderliche Daten (DTOs, Ergebnisse).
- Zugriff auf die GitHub-API nur über einen eigenen Client im Paket `github`; die Metrik-Berechnung arbeitet auf
  eigenen Domänenobjekten und ist ohne Netzwerk testbar.
- Zeitangaben als `java.time.Instant` bzw. `Duration`, Zeitraum-Berechnungen in UTC.
- Einrückung mit Tabs, wie im generierten Code.

## Fachliches

Die Definitionen der Metriken stehen in `docs/metrics.md`. Wenn ein Issue davon abweicht, gilt das Issue; die
Dokumentation wird im selben PR angepasst.
