# Påkledning: slik tar du på drakten

Utkast 25.12.2026. Fredrik ønsker at det å ta på drakten skal være en opplevelse, slik som i filmene.

## Prinsipp

Hver generasjon har sin egen måte, og hvert nivå er raskere og friere enn det forrige. Da **merkes** fremgangen: først står du fast ved en montør i ti sekunder, til slutt trykker du deg på brystet i fart.

| Drakt | I filmene | I modden | Tid (startverdi) |
|---|---|---|---|
| Mark I | Boltes på for hånd, del for del | Tas på som vanlig rustning, én del om gangen, med hammerslag og gnister. Å bli hjulpet av en venn går dobbelt så fort | 2 s per del |
| Mark II, III | Robotarmer i gulvet i verkstedet | **Monteringsplattform** (3×3): gå opp på den, armer reiser seg og setter på støvler, bein, bryst, armer, hjelm. Masken klapper igjen til slutt | 7 s |
| Mark V | Koffert som folder seg ut | Kofferten legges ned eller holdes, plater vokser fra hendene og utover | 3 s |
| Mark VI | Ring med robotarmer | Samme plattform, oppgradert og raskere | 4 s |
| Mark VII | Kapsel som finner deg via armbånd, også i fritt fall | Kapselen flyr til deg og lukker seg rundt deg. Virker mens du faller | 2 s etter ankomst |
| Mark XLII | Løse deler som flyr hver for seg | Hver del kommer for seg fra stativet og smeller på plass i tilfeldig rekkefølge. Kan også sendes til en venn | 0,4 s per del |
| Hulkbuster | Bygges utenpå drakten fra Veronica | Fra kapselen, del for del, utenpå en drakt | 5 s |
| Mark L, LXXXV | Flyter ut fra brystet | Vokser utover fra reaktoren | 1 s |
| Av | Gangbroen på Stark Tower tar delene av mens Tony går | **Landingsbro:** gå over den, og drakten plukkes av del for del og havner på stativet | mens du går |

## Slik kan det lages

- Palladium kan flytte og dreie hver del med en MoLang-verdi. Hjelmen bruker det allerede. En ny verdi, `stark_fusion.suit_up(del)`, går fra 0 til 1 og styrer hvor platene starter og når de er på plass.
- Palladium har også et eget draktstativ (`SuitStand`), som kan være utgangspunktet for verkstedet.
- Serveren bestemmer hvor drakten er og når den er på. Animasjonen er bare pynt, så ingenting kan mistes eller dobles.

## Regler

- Blir du skadet, går du bort eller logger ut, avbrytes det trygt: hele drakten er enten på deg eller der den var.
- Har du annen rustning på, legges den i ryggsekken. Er den full, sier JARVIS fra og ingenting skjer.
- Du kan alltid ta på drakten på vanlig måte uten animasjon.
- Innstilling for kort animasjon.
- Vennene dine ser og hører det samme som deg.
