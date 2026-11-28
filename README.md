# BSkrzynia (Paper 1.21.11)

Animowane skrzynki z edytowalnymi dropami.

## Budowanie
Wymagany JDK 21 i Maven:

    mvn clean package

Gotowy plik: `target/BSkrzynia-1.0.0.jar` -> wrzuć do `plugins/`.

## Komendy (uprawnienie `bskrzynia.admin`)
- `/bskrzynia create <nazwa>` - tworzy skrzynkę z przedmiotu trzymanego w ręce
- `/bskrzynia delete <nazwa>` - usuwa skrzynkę
- `/bskrzynia edit <nazwa>` - edytor dropów (klik w swój ekwipunek = dodaj; LPM +5%, Shift+LPM -5%, PPM usuń)
- `/bskrzynia give <gracz> <nazwa> [ilość]`
- `/bskrzynia giveall <nazwa> [ilość]`
- `/bskrzynia on|off <nazwa>`
- `/bskrzynia animation <nazwa> <typ>` - BEAM, BLACKHOLE, CLOCKWORK, DRAGON, EXPLOSION, FIREWORKS, GALAXY, HELIX, LIGHTNING, METEOR, PORTAL, SHUFFLE
- `/bskrzynia reload`

Otwieranie: PPM przedmiotem-skrzynką. Dane w `plugins/BSkrzynia/crates.yml`, wiadomości w `config.yml`.
