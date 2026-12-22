# Changelog

What each version of Rootology brings, for the people who use it and run it. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow
[Semantic Versioning](https://semver.org/). The GitHub Release of each version carries its section here.

## [Unreleased]

### Fixed

- When Telegram asks the app to slow down, it waits the time Telegram asks before checking for new messages again, instead of asking every second and filling the server log (#157).

## [0.8.0] - 2026-12-20

### Changed

- A morning weather alert says when the region's official warnings are not available, so that silence is not read as "no warnings"; no separate notification is sent for it (#198).
- The Italian zones (north, centre, south) are gone: calendars come only from a garden's or a place's own climate. A question such as "Cosa semino al nord?" is answered for the garden it is asked in, with a note that says so, and outside a garden the app asks for which place (#148).
- A garden with no climate data says so under the answer, in Italy and abroad, instead of saying that the calendars cover Italy only (#148).

### Fixed

- "What is growing in my garden?" is always answered at once from the plantings recorded there, also when there are none, instead of sometimes waiting for a person (#204).
- "Now" and "this month" in a question always mean the month at the garden, never the date the language model has in mind (#203).
- "What can I sow now?" where the winter is too cold for one of the month's perennials, like kiwi in Turin, is answered at once: in open ground that crop is left out, with a note that says why, instead of the whole question waiting for a person (#202).
- A service that keeps failing and recovering, like MeteoAlarm answering HTTP 500 on and off, now emails the admins at most once every 6 hours instead of at every reopening of its circuit (#197).
- An area deleted while the morning weather alerts are being prepared can no longer stop them for every garden (#201).
- The usage figures no longer count a Jev call for a question about a crop or organism the knowledge base does not know: none is made (#205).
- The usage figures count a Jev call only when a request was really sent: not while Jev is unavailable and its circuit is open, nor again when a person answers a waiting question (#206).

## [0.7.0] - 2026-12-11

### Added

- The dialog that adds a planting to an area shows, under the crop field, the crop's family and use and one icon per check the garden's rules give: a companion (whichever way the pair is declared) or an antagonist already growing there, the same family as the crop before it, too little light (or an unknown one), a month outside its sowing or planting window and a winter it does not stand in open ground; each is a warning with its sentence as tooltip, never a block, and it comes from the same code as the proposals for the free areas (#185).

### Changed

- A garden's local time comes from its coordinates: the time zone is stored when the coordinates are saved (an IANA id from GeoNames, like the altitude), and the month of a question, the calendars, the proposals and the garden's pages follow the garden's own day; without a stored zone, Italian time as before (#158).
- The morning weather alerts are checked at 7:00 of each garden's own local time (the job runs every hour and takes the gardens where it is 7), on the garden's own day; an email or Telegram digest holds a notification while it is quiet where it happened (the garden's local time, Italian time for one with no garden) and sends it after; the dates and hours shown about a garden (its questions and answers, its notifications, the official warnings, the plantings and the areas) follow the garden's zone, while the dates about the account or the app stay on Italian time (#158).
- A question about a crop or an organism the knowledge base does not know (for example “aglione”) is answered at once with “I don’t know it yet” and no longer waits for a person; a member can propose it as another name of a known crop, and curators see the names asked and not found (#180).
- A question asked on the garden home is answered there, in a dialog over the page, with "OK" to stay and "Go to questions" to open it on the Questions page; an off-topic refusal, the choice of a place or garden and a question waiting for a person are handled in the dialog too (#178).
- A question asked on the gardens overview is answered there too, in the same dialog (#179).
- The garden home shows every warning first: one compact row under the title with the region's official warnings grouped by level (the level, each phenomenon, when the last one ends) and the alerts Rootology computed in one group of their own, each group opening its detail in a dialog; the two warning cards are gone, and what grows now comes right after the weather (#176).
- The first steps of a garden sit in one row on a wide screen, two per row on a phone, with the progress in the title ("Primi passi · 2 di 4") (#177).
- MeteoAlarm's disclaimer is shown in Italian too, with MeteoAlarm's original English text under it, as its terms ask (#175).

### Fixed

- MeteoAlarm's slow replies (4-5 s) no longer count as failures: its read timeout goes from 5 to 15 s, so fewer operational alerts reach the admins (#194).
- A place chosen from the place search keeps its usual name in the page's language: Lyon is no longer saved as "Lion" (#184); existing gardens keep their stored name.
- MeteoAlarm's disclaimer reads exactly as its terms give it ("National Meteorological and Hydrological Services") (#175).
- On an English page, the garden home names the crops growing now in English, as the areas page already did (#182).
- In the history, the card of an answer about control methods no longer lists the knowledge base's English labels (the answer's own text already says them, as the answer card does), a card left with no values shows none, and a long value wraps inside the card instead of running past its edge (#183).

## [0.6.0] - 2026-11-24

### Added

- Perennials that do not stand the garden’s 1-in-5 winter minimum are now flagged: their chip on the garden home gets a snowflake with the verdict, and the answers about planting them say that in open ground they do not survive the winter there, while in a pot they can be sheltered, and a crop proposed for an area follows the same rule (#147).
- The morning alert carries one line when the garden’s region has active official MeteoAlarm warnings: how many, the highest level and its phenomenon, and where the detail is, once per garden and day and never repeating the warning’s own text, which the card on the garden home keeps as it is (#168).
- The official warnings show the part of the region the issuer names, such as the coasts or the Apennines (#171).
- The garden home shows MeteoAlarm’s official warnings for the garden’s region in Italy, refreshed every few minutes (#136).
- An admin can block a whole account that only creates useless traffic, with an optional short reason, and unblock it again: a blocked person keeps their gardens, questions and history, but cannot sign in or use the app (an open session stops at its next page), sees a page that says so and how to ask for a review, and is told by email; only an admin decides, nobody blocks themselves, and the last admin is never blocked (#165).
- A nightly check flags an account that only creates useless traffic — signed in days ago, a member of no space with a garden, and its recent questions mostly outside gardening — and tells the admins in the app, by email and by Telegram, with the counts and never a question; the Administration page lists the flagged accounts above the usage, where an admin blocks the account (with the reason prefilled from the counts and editable) or dismisses the flag, and an account is never flagged twice (#165).
- The garden home shows how many areas are free, and "Propose" suggests up to three crops for each one this month, for one or two goals (quick growth, variety, beneficial insects, soil), with how and when they go in, a question mark where something is not known, and "Plant" to record one after asking; an area the decision layer is not sure about goes to a person of the space instead (#141).
- Questions such as "Cosa posso fare contro gli afidi?" are answered with the control methods of the pest or disease, grouped by kind and saying how well each is supported, with a reminder to read the label whenever a substance or a microorganism is named; an unknown pest goes to a person (#140).
- Eight service plants and green manures: French marigold, pot marigold, nasturtium, phacelia, sweet alyssum, white mustard, common vetch and crimson clover, marked as service crops so they are left out of the "what can I sow now" answers while their own sowing months still answer, with their families, their FAO ECOCROP needs where ECOCROP has them, and three of them declared as control methods against glasshouse whitefly, diamondback moth and flea beetles, each with its evidence (#140).
- Pests and diseases are found by their common names too, such as "lumache", "ferretti", "tuta absoluta" or "potato blight" (#140).
- Fifteen more perennials: almond, walnut, hazelnut and chestnut; grapefruit, citron, bergamot and lime; lemon balm, tarragon, winter savory and lemon verbena; asparagus, cardoon and Jerusalem artichoke, with chestnut's planting and pruning and walnut's summer pruning from the Abruzzo integrated production rules, editorial months for the others, and their FAO ECOCROP needs and frost hardiness (#139).
- Nine more fruit trees: olive, table grape, fig, persimmon, pomegranate, kiwi, loquat, black mulberry and jujube, with planting and pruning months from the Abruzzo integrated production rules for kiwi, grape and olive, editorial months for the others, and their FAO ECOCROP needs and frost hardiness (#139).
- Nine pome and stone fruit trees: apple, pear, quince, peach, nectarine, apricot, plum, cherry and sour cherry, with planting and pruning months from the Abruzzo integrated production rules, their harvest months and their FAO ECOCROP needs (#139).
- Eight berries: blueberry, raspberry, blackberry, red and black currant, gooseberry, goji and aronia, with their planting, harvest and pruning months and, where FAO ECOCROP has them, their needs (#139).
- Seven perennial herbs: thyme, oregano, mint, marjoram, chives, bay laurel and lavender, with their planting, harvest and pruning months and their FAO ECOCROP needs (#139).
- Five citrus, the first fruit trees: lemon, sweet orange, mandarin, clementine and kumquat, with their planting, harvest and pruning months and their FAO ECOCROP needs; questions such as "Quando si pota il limone?" are now answered from the pruning months, and nothing is guessed for a crop that has none (#139).
- The garden home and the area cards say when each crop growing now is usually harvested, as the harvest months of the garden's own climate (a small basket with "lug–set", the whole sentence as tooltip), and say nothing where there is no such window (#131).
- 22 more annual crops: beetroot, turnip, parsnip, celeriac, sweet potato, Brussels sprouts, kohlrabi, borage, purslane, shallot, spring onion, chickpea, lentil, grass pea, cowpea, runner bean, sweet corn, okra, dill, coriander, chervil and cape gooseberry (alchechengi), with their sowing and harvest months and FAO ECOCROP needs (#139).
- The morning weather alerts grow from two rules to six: extreme heat (a day's maximum at or above a growing crop's ECOCROP limit, with the crops it cannot check named), heavy rain (30 mm in a day or 10 mm in an hour), a possible strong wind (11 m/s or more, worded as a possibility since MET Norway has no gusts and is unreliable in complex terrain) and a reminder to water after three dry and warm days, only where pots, planters and raised beds dry out first; each has its own colour and icon on the garden home (#137).

### Changed

- The weather alerts and the official warnings have their own drawings: a warning triangle in the level’s colour, a snowflake, a thermometer, a cloud with rain and lightning, a gust, a spotted leaf, a watering can (#169).
- The notes under an answer use the same drawings: the snowflake for frost, the spotted leaf for late blight (#170).
- The welcome page says up front that Rootology is designed for vegetable gardens in Italy, and the garden dialog says what that means for a garden abroad (#164).
- The months when a pest or disease threatens a crop follow the garden's climate: "what threatens my garden this month" moves them as that crop's own sowing and harvest windows move, so a garden in Turin no longer sees a pest in the months its crop's season has left behind, while Vasto and Palermo keep the months written for central Italy (#162).
- A crop named with its plant form is found: "fig tree", "albero di fico", "piante di limoni" (#139).
- Questions about what to sow or plant now are answered directly far more often instead of waiting for a person: the decision layer is told what the app's calendar rules derive, and that planting counts as sowing (#69).
- A winter pruning now moves later only where spring comes later than at Vasto, so it stays in January at Vasto; in colder places the pruning months of thyme and bay laurel move later than before (#139).
- Perennial crops (artichoke, strawberry, rosemary, sage) are no longer part of the rotation advice, and once established, from their second year, the frost alert judges them on how much cold an adult plant stands instead of a seedling (#139).
- The forecast is asked for at the garden's altitude when it is known, so MET Norway adjusts the temperatures to the garden's own elevation and a garden on a hill gets its minimum temperatures, and its frost alerts, closer to reality; two gardens at the same point with different altitudes now keep a forecast each (#135).

### Fixed

- A person whose account is blocked while the Ask page is open is taken to the blocked page at the next question, instead of a generic error (#166).
- A blocked account with no usage in the last seven days is listed again on the Administration page, in a "Blocked accounts" section above the usage, where an admin can unblock it (#167).
- The weather alert cards of the garden home and the gardens overview no longer miss alerts once a person has received fifty newer notifications of any kind: they read every weather alert of that space, or garden, of the last three days (#155).
- A digest email whose send fails is no longer lost: the notifications stay pending and the next run sends them (#153).
- A garden whose weather check fails no longer stops the morning alerts for the other gardens: the failure is logged with the garden's id and the check moves on (#154).
- Two people answering the same waiting question at the same moment no longer both get through: the second is told that someone else is answering it, and an answer that fails leaves the question waiting (#152).
- "Cosa semino nell’aiuola?" with no plot name is read as a question about one of the garden’s plots, which the app then asks for, and no longer answered with the whole garden’s list without the plot’s rotation check (#149).
- With the keyboard, Tab now reaches the content of the signed-in pages after the top bar; before, it went round the top bar only (#88).

### Security

- Spring Boot 4.1.3 (Spring Framework 7.0.11, Spring Security 7.1.3) for the Spring advisories of 2026-11-19; none of them reached Rootology's configuration (#145).
- Java 25.0.5.1 in the server image (Temurin `25.0.5.1_2-jre-resolute`) for Java4Shell (CVE-2026-114938); the current server's CPU could not reach the vulnerable path (#146).

## [0.5.0] - 2026-11-17

### Added

- Rootology can be installed on a phone or a computer like an app (Android's round icons too), and opened without a network it says so with a page of its own, never an error: nothing of a garden is kept on the device (#134).
- An area can declare its hours of direct sun, in summer (April–September) and in winter (October–March), each optional: when a season has them they count more than the declared level (6 or more full sun, 3 to 5 part shade, fewer shade), the card shows them next to the sun and its icon the level of the current month, and the tooltip says who declared them and when (#89).
- A question can name a place ("cosa semino a Torino?"): the sowing and harvest calendars and the forecast are
  those of that place, inside a garden or not, and a calendar question outside a garden, a place not found or
  one that matches several towns, and a garden question outside a garden now ask which place or garden instead
  of escalating: the person picks it with one tap in the chips under the question, or searches another place,
  and a place's answer offers to create a garden there (#107).

### Changed

- Navigation by levels, with no side menu: the app opens on the space's gardens, a garden opens its home, and each level's sections (areas, Ask, waiting questions, knowledge, members) are icons with a count in the top bar, or in the bottom bar on a phone; a back arrow leads to the level above and the breadcrumb is clickable; the spaces, the pages for a role, Sources and Privacy move to the person menu; each garden's card counts its crops growing and its questions waiting (a zero too) and its weather alerts of the last three days; Ask and the waiting questions are one page, Questions, whose count says how many wait, and "See all" opens every waiting question with the history filtered to them (#132).
- The garden home has a Questions card (the question field, the three newest waiting questions, "Go to the questions" and "See all"), and what grows lists every area with a plus to sow or plant there and "Add an area"; the buttons at its top right are gone; the town is beside the garden's name, and the weather card opens with the weather of now, MET Norway's forecast for this hour (#133).
- The garden home is clearer: the climate sits beside the weather (closed under a one-line summary on a phone), with an ice crystal for frosts, a mountain for the altitude and the AgERA5 cell said as the source; the weather says when it was updated; what grows has a sprout, each area's sun this month, how and when each crop went into the ground, and a link to the areas; the waiting questions show the three newest with "See all" (#130).
- The two cards of Ask's history that are not answers, a question refused as off-topic and one escalated and never answered by a person, follow the same rule as an answer: inside a garden they no longer say the page's garden again, and at the space level they still name it (#123).
- The site's root, for a visitor who is not signed in, redirects permanently (301, never cached) to the welcome page instead of temporarily, so search engines index /welcome as the page itself and not as a duplicate of "/" (#124).
- Each person chooses the name others see, in My account or in a short prompt at their first sign-in (which can be skipped); it can be changed freely, no two people show the same name, and it replaces the login in members, questions, waiting questions, answers, notifications, emails and the person menu. Admin pages show the name with the login. A personal space still called after the login takes the name (#106).
- The members page is one page with the invitations: "Invita" is its main action, the pending invitations a section under the members, and members are cards readable on a phone. An owner changes a role or blocks a member instead of removing them: a blocked member stays listed, no longer sees or uses the space, keeps their questions and can be unblocked. A change of role, a block and a member who leaves can carry a message, which arrives as a notification in the app, by email and on Telegram (title and link only). The old invitations page forwards to Members (#105).
- "Quando pianto il cavolo?" also says when to transplant it: cabbage April–August, savoy cabbage and Tuscan kale June–August, after the seedbed months (editorial, to be verified) (#115).
- Ask's suggested questions are one Tab stop: the arrow keys move between the chips and Tab leaves the group, and Esc closes the history from inside it and gives the keyboard back to the toggle. The reuse action is "Riusa" with an up arrow, the word beside it on a wide screen and the icon alone on a phone (#120).
- Inside a garden an answer card and a waiting question no longer say the garden again: it is in the breadcrumb and in the page's context line, and the card names it only when the question was about another one, always at the space level. "Dati usati:" appears only when it adds something to the line above, so it no longer repeats the last frost the page already shows; a place the question named, a zone from an older answer and a month the question named stay (#121).
- A sowing or planting answer says how each month or crop goes into the ground: "in semenzaio febbraio–marzo, trapianto aprile–maggio" for tomatoes instead of one list of months that read as planting out in February, and "cosa semino a febbraio" marks the seedbed crops. The answer card groups the values the same way, and a past answer keeps them (#112).
- A calendar answer starts with what it means for the month it was asked in, worked out from its months: "Non adesso · da febbraio: semina in semenzaio" or "Sì, adesso: trapianto", so a sentence about February cannot read as "now". An answer a person gave says who answered instead of showing a confidence bar (#116).
- On a phone, Ask's question field and its button sit on one line above the bottom bar, and the last suggested question is no longer hidden under them, also outside a garden. A person's "no" no longer shows a "no values" badge (#117).
- Ask speaks the gardener's words: "Chiedi a Rootology", no "livello decisionale" or "cella climatica", "Dati usati:" in the fold, and a person's answer no longer reads "un revisore umano" or repeats the decision layer's numbers as their note (#118).
- Ask's history is lighter: only the "In attesa" and "Mie" filters, and only when they help, "Chiesta da" only in a space where others ask, the open questions marked in the list, a × to close an answer, and the suggested questions after the answers (#119).
- In Ask's history a calendar answer's card says "Non adesso · da febbraio" instead of a check beside its months, an answered question carries no mark (only waiting and off-topic ones do), and at the space level the garden is text before the date rather than a chip like the answer's values (#122).
- In Ask the answer comes first: once the page shows an answer, the suggested questions move under the newest one as "Altre domande", three at most. The "why" fold speaks in words: "i fatti trovati non bastano a rispondere" instead of a probability, which stays as the words' tooltip; an answer saved before sources were recorded says so instead of "no source"; and the climate line says what it is ("Calcolata con: …"). "Chiedi di nuovo" is now "Riusa la domanda" with a reply arrow, since the refresh arrow read as spending a question again, and it puts the cursor in the field (#114).
- Ask keeps one accent and one shape for every question: the open history button and the history's badges are neutral, the values under an answer too, so green marks only where to act; an answer, a past answer and a waiting question all start with the question and when it was asked, and a waiting question carries its violet edge in Ask as in Escalations (#113).
- Ask is easier from the keyboard and with a screen reader: on a wide screen the question field takes the keyboard when the page opens with nothing else to show, the history cards' open buttons say which question they open, the suggestion, choice and filter chips have a clear focus ring and 8 px beside their words, the page title is an h2 under the wordmark, and the slogan stays at 11 px on a phone (#113).
- The suggested questions name a crop as Italian does, with its article: "Quali parassiti minacciano la fragola questo mese?", "Quando raccogliere la lattuga?" (#111).
- The fold under an answer says what it holds: "Perché aspetta?" on a waiting question, one plain line on what the reliability means, only what the line above the answer does not say (the climate and its source), and "Nessuna fonte registrata" on a past answer stored without sources; "senza orto" has the same capital where it starts a line or a chip, and the space-level line no longer speaks in the first person (#111).
- Ask says what the answer will assume before the question: inside a garden its name, the last frost of its site and the month; at the space level the month, and that the place is asked for when a question needs one (#110).
- In Ask a question waiting for a person reads as a promise: a person of the space will answer and you will be told; the decision layer's reason and number are under "Why this answer?", and the answer form opens with "Answer it yourself" for who may answer. The waiting questions page keeps the full form (#110).
- Answer values are shown in the person's language (months as words, crops and pests by their name) and the answer card no longer repeats the values its sentence already says; the history cards keep them all (#110).
- At the space level one waiting questions page lists every waiting question of the space, of every garden and without one, each card naming its garden and answering in it, and it updates by itself when a question starts waiting or is answered (no refresh button); "Questions without a garden" is gone from the menu. The history at the space level lists every question of the space with the garden's name on each card and a garden filter, and the history button says "History" next to the count on a wide screen (#109).
- The history in Ask lists the questions still waiting for a person at the top, opens them in Ask to answer or follow, and has filters by outcome, by who asked and by period (#104).
- The waiting questions menu is shown only to who can answer them: guests are sent to the history instead (#104).

### Fixed

- On a phone a page title no longer breaks letter by letter beside its actions: the actions move to the next line (#126).
- An answer opened again from the history or a notification shows its warnings (frost, late blight, missing data) and its sources, as when it was given, with the context above the answer; answers stored before keep only their sentence and values (#110).
- A crop or pest named in the plural ("i pomodori", "tomatoes") is found: such questions used to get no facts and wait for a person (#108).

## [0.4.1] - 2026-11-13

### Fixed

- Search engines can read the sitemap: `robots.txt` no longer blocks the file it points to (#101).

## [0.4.0] - 2026-11-13

### Added

- Areas instead of plots: a growing unit is now an area (open field, raised bed, planter, pot or greenhouse,
  each with its icon), shown as one card per area with the crops growing in it and their days, harvested on the
  day you choose with an undo while the toast is shown, a planting entered by mistake deleted after a
  confirmation, the area's past plantings folded away under Details, and the area dialog in two steps with the
  exposure behind Details. The page is `/spaces/{space}/gardens/{garden}/areas` and the old `plots` link
  forwards there. Frost checks for a greenhouse or tunnel still use the outdoor minimum and say so, in answers
  and in the morning alerts, and a question such as "cosa semino nell'aiuola Nord?" finds the area "Nord" (#85).
- On a phone, inside a garden, a bar at the bottom (Home, Ask, Areas, Waiting questions with the count),
  "Skip to content" as the first Tab, and the app installable from the home screen with no offline use (#88).
- Search engines can read the public pages: `robots.txt` and `sitemap.xml` answer without a sign-in, and the
  welcome, sources and privacy pages state their canonical address (#91).
- Search results and shared links describe the public pages: their title, a description and a preview with the
  sprout are in the page Rootology sends, in the browser's language (Italian for a crawler), and `robots.txt`
  lets a crawler run the script that draws the page. The welcome page's title is now "Rootology, l’assistente
  per il tuo orto" (#101).

### Changed

- Enter in Ask's field asks the question, like the Ask button (#87).
- The welcome page says that answers come from a knowledge graph whose facts each cite a source, with a link to
  the Sources page, and that Rootology does not extrapolate (#87).
- The history is beside the question: Ask has a History button (a clock with the count of questions) that opens
  the questions asked in this garden, or in the space outside a garden, as a column on the right, with a search on
  their words; on a phone the question and the history take turns. A past question opens its answer on Ask, with
  "ask again" and "copy". The History menu item is gone; old History links and the notifications of an answered
  question lead to Ask (#100).
- A visual identity of its own: the sprout's green instead of the default blue, in light and dark, titles and the
  wordmark in Fraunces, the slogan "Ask. Know. Grow." on the welcome page, and hand-drawn icons for the five kinds
  of area (#87).
- Frost, pest and waiting questions keep their own colours everywhere (weather card, alerts, answers, map), the
  gardens map turns dark with the app, and empty pages show a small drawing instead of a bare sentence (#87).
- Knowledge is in the side menu outside a garden too, since the proposals belong to the space (#87).
- The sprout in a circle is now the third "o" of Rootology, always with the slogan "Ask. Know. Grow." under the
  name, and the browser and home-screen icons show it too. The welcome page draws how the app works, Ask, Know
  and Grow in a circle, instead of the radish, and every public page has Sign in at the top right, with GitHub,
  Google and a way to ask for an invitation (#87).
- The welcome page shows its four features as drawings: answers with their sources, it does not guess, it sees
  problems coming, a garden to share. Asking for an invitation starts from Sign in at the top right, which
  says how. Signing out now lands on the welcome page, with a short notice. In dark mode the gardens map's zoom
  buttons are dark too (#87).
- The gardens page is simpler: the map and a list of cards side by side (on a phone one at a time, with a
  Map / List button), "New garden" at the top right, no more map / table / both choice. The place search on the
  map starts from two letters, so towns such as Ro are found, with exact names first, Italy's before the others,
  and the country only for places abroad; a button centres the map where you are. The map's credits button is
  visible in dark mode, and a map tile that fails to load no longer hides the whole map (#87).
- Every page opens the same way: its title on the left and its main action on the right ("New garden",
  "Add an area", "Refresh", "Mark all as read"), with a short fade as it opens (none when the device asks for
  less motion). Short messages at the bottom carry an icon and a colour for done, a problem or information,
  and Undo where an action can be taken back (#87).
- A lighter answer card: the answer and its values first, only the warnings to act on in sight, the
  confidence in words (high, good, fair) and the rest (full context, other notes, sources) under "Why this
  answer?" (#83).
- Ask empties the question field as soon as a question starts: the question stays on its card, with "ask again".
- On a phone the notifications are one card each (unread dot, when, the whole text wrapping, space · garden
  and the open action), so nothing is cut at 360 px (#93).
- Asking no longer blocks the page: the question runs in the background, a card shows it with the seconds so
  far, the button is disabled meanwhile, and the visit's answers stack below the field, the newest first, each
  with "ask again" and "copy". The long paragraph of instructions is now a few suggested questions chosen by the
  month and by what grows in the garden, and on a phone the question field stays at the bottom of the screen like
  a chat (#82).
- A waiting question is a card on Escalations and in Ask: the question, its context, why it waits, the notes,
  who asked and when, and the answer on the card itself, with the proposed values as removable chips, a field
  with suggestions from crops and organisms, and an explicit "none" (#86).
- A new garden no longer shows empty grids: plots, plantings, waiting questions, escalations, history,
  notifications, proposals and the gardens overview say what is missing and offer the next step, the answer
  form appears only when a question waits, and the garden home shows four guided first steps until they are
  done (#81).
- The history speaks to gardeners: a title, the date, the question, the answer's values, who asked, the
  outcome and the context, an empty state with a way to ask, and a click on a row opens the full answer card.
  The quality suite's own columns (case, noise, arbiter, match, confidence) are gone from it, and live only in
  Compare for QA; the page refreshes when it opens, without a Refresh button (#80).
- The answer no longer repeats the notes shown below it as callouts, and calls a vegetable garden "orto"
  (#79).
- Dates are short and localized ("3 mag", "12 giorni fa"), the sources of an answer have short translated
  titles, and the plots header keeps only town and country (#79).
- The personal space is named after its owner, and an owner can rename a space from the members page (#79).
- The question count shows only when five or fewer questions are left today (#79).
- On a phone the weather scrolls in one row, the history shows one card per question, the drawer names the
  current garden, and the notification preferences moved to My account, with a link from the notifications
  page (#88).
- Dark mode uses GitHub's dark palette (a near-black canvas, neutral greys, GitHub's blue, red, green and
  amber) instead of Lumo's slate blue; light mode is unchanged (#75).
- The garden home is a grid of cards: the question field with Ask and two compact actions on top, then the
  weather, the alerts of the last three days coloured by severity, the questions waiting for a person with
  their count, what grows as chips per plot and the climate of the site, with the AgERA5 cell as a source
  line. The weather card now lives only there: the plots page shows at most a frost marker linking back to
  it (#84).

### Fixed

- A waiting question’s notification says who asked and the question in the reader’s language, in the app and
  in the email, instead of the service’s English sentence; the phone card shows the details again (#94).
- Signing in from Safari no longer ends with a download of `apple-touch-icon.png`: the icons Safari asks for at the root are public images.
- A note about a garden or plot named in the question shows the names instead of "{0}" and "{1}" (#86).
- On a phone the space switcher moves into the side menu, the space and garden names leave the navbar and
  the wordmark shrinks to the sprout on very narrow screens, so the account menu is no longer pushed off the
  screen (#79).
- The garden's pages, menu items and links use one name each: the plots are not called "the garden" and no
  longer use a house icon, and the home page is "Home" (#79).
- A failed action says what the person can act on, or a generic sentence with a request reference, instead
  of the service's English message (#79).
- A person waiting for an invitation can leave the request page: the arrow at the top signs them out and
  goes back to the welcome page, which they can also open by its address (#76).
- The gardens map's popups show the weather now for a garden just added or moved, and for gardens where
  nothing grows: a new place's forecast is fetched in the background when the garden is saved, and every
  garden's forecast is refreshed every 6 hours (#74).
- A notification of a waiting question that someone answered no longer stays in the bell's count with no way
  to open it: it counts as read once the question has its answer, and those left unread before are cleared
  (#73).

## [0.3.0] - 2026-11-11

### Added

- A person can request an invitation from the welcome page after signing in with GitHub or Google; admins
  approve or reject it in Administration and are notified by email and Telegram (#65).
- The gardens of a space are on a map, beside the table (below it on a narrow screen); the map alone is
  shown first, and the person chooses map, table or both, which the browser remembers. A marker opens a
  garden's essentials (town, altitude, approximate coordinates, what grows today, the questions waiting) with
  the same actions as its row: open, edit and delete. A click on a marker selects its row, a selected row
  centres the map on it, and gardens on the same rounded point share one marker with their count. Each row of
  the table has a gear menu with those actions. Zoom buttons, and a search that moves the map to a place by
  name. A click on land offers to add a garden there, for whoever may change the garden, and opens a shorter
  dialog with the place already filled in; a click on water says so instead, and coordinates typed by hand that
  look like open sea are questioned before saving. The map is MapLibre GL JS on the free OpenFreeMap tiles and
  never blocks the page: when it cannot load, the table keeps working (#66).
- A question can name a garden of the space ("cosa cresce nel terrazzo grande?") or a plot of the current
  garden ("cosa semino nel davanzale?"): it is answered for that garden or plot, says so, and is kept in that
  garden's history; a name that matches no garden or several waits for a person instead of being guessed
  (#57).
- The gardens map's popups show the weather now, from the stored forecast: MET Norway's symbol with the
  temperature and, when the hour covers one hour, the precipitation (#67).
- A garden can be deleted, from its row's menu or its popup, after a confirmation that names it and its plots:
  its plots and plantings go with it, its questions and notifications stay in the space among the questions
  without a garden (#66).
- Open, edit and delete in the app's rows and in the map's popups are icons, with their word on hover and for
  screen readers; in a popup the altitude, the crops growing and the questions waiting are icons with a value
  or a count, the questions waiting highlighted when there are some. Deleting a plot or a crop now asks first, like a
  garden (#66).

- Notifications also reach the phone: a person links their Telegram account once, with a one-time code from the
  Notifications page, and from then on waiting questions, answers and weather alerts arrive there too, promptly
  and without opening the app. A Telegram message says the space, the garden and the title, with a link back to
  the app; the question, the answer and the alert text stay here. Each channel has its own switches per kind, the
  quiet hours cover both, a blocked bot is reported in the app, and the link can be removed at any time. Without
  a bot token the feature does not appear at all (#38).

- A question that is clearly not about gardens is no longer sent to a reviewer: Jev first judges whether the
  question is about the garden, and only a clear no gets a fixed, polite answer ("Rootology answers only about
  gardens and growing") with no answer attempt and no waiting question. A button under the answer asks the same
  question anyway; a question Jev is unsure about, or when Jev is unavailable, takes the normal path, and a
  refused question is kept in the history and counted like the others (#53).

- One question, one context: the answer, the history and the waiting question use only the garden the
  question was asked in (zone, month, forecast, what grows, plots), the question's own words win over the
  garden with a note when they disagree, and a plot that does not exist or matches several, a garden question
  asked outside a garden and a garden deleted meanwhile wait for a person instead of guessing. Every answer,
  history row and waiting question says what context it used (space, garden, plot, zone, month), and keeps
  it, so whoever answers knows what the question was about (#55).
- The space and the garden are the working context, and the URL is the only source of it: the gardens
  overview, the garden's home (today, weather, what grows), and Ask, Plots, Escalations, History and
  Knowledge under the garden, plus the space level for the questions asked outside a garden; members and
  invitations on their own pages, the curators' queue on its own; questions, escalations and history
  record their garden, and a notification of another space or garden asks before opening it. Old links
  lead to the space's only garden, or to the overview (#56).
- Each plot can record its orientation, direct sun, wind and floor (balconies and terraces), declared by the
  gardener; the "what to sow now" and "what to sow in this plot" answers warn when a crop needs more light
  than the plot gets, and name the crops whose light needs are unknown (#54).
- Whoever answers a waiting question sees its notes: the same warnings and remarks an answered question shows
  (a missing forecast, a plot that was not found, a question asked outside a garden), kept with the waiting
  question and also checked by the quality suite when a question escalates (#60).
- When someone answers a waiting question, the person who asked gets a notification in the app and an email
  with who answered and a link to the answer; the other members only see their notification resolved (#51).

### Changed

- Sowing and harvest windows are now each garden's own, derived from its climate profile instead of an
  Italian zone: AgERA5's 1-in-5-years frost dates, corrected for the garden's altitude, move the central-Italy
  calendar only where the garden's frosts make a window impossible. The window rule `frost-shift-v1` replaces
  `zone-shift-v1`; the curated central-Italy windows are Vasto's, a zone named in the question uses that
  zone's reference site, and a garden abroad gets its own calendar with a note. The garden's home shows
  "Clima dell'orto" with the altitude, both frost dates, the cell and "AgERA5 1996–2025"; the answer's context
  line shows the last frost the calendar used (#62).

- The Privacy page names exactly what stays in the browser: the `JSESSIONID` session cookie and its
  attributes, when it ends, the local storage key of the light or dark choice, and the fact that GitHub and
  Google set their own cookies while signing in. Still no consent banner (#64).
- Sources and Privacy moved from the side menu to a small line at the bottom of the menu and of the
  public pages (#63).

### Fixed

- Waiting questions and their notifications can no longer be mixed up by a repeated internal id: each
  question gets a random identifier that never repeats (#61).
- A pest question no longer mentions the Italian sowing and harvest calendars for a garden abroad, and its
  context no longer shows a zone that played no part in the answer (#58).
- The welcome page no longer shows a back link to itself for visitors (#50).

## [0.2.0] - 2026-11-06

Everyone signs in again once after this release: sessions live in memory, and the ones from before it are not
recognised.

### Added

- A public welcome page explains Rootology and offers sign-in with GitHub or Google; visitors no longer land
  straight on GitHub (#47).
- Admins get an email, in Italian and once per event, when Claude, Jev, MET Norway or GeoNames keep failing,
  and when the server's disk is 90 % full. It reaches admins with an address in Notifications (#27).
- Metrics for admins at `/actuator/metrics`: questions by outcome (answered, escalated, failed), the decision
  layer's confidence, and the duration and failures of calls to external services (#27).
- The health check reports `DEGRADED`, still with HTTP 200, while an external service is not answering;
  liveness and readiness (Postgres and Neo4j) checks for the deployment (#27).
- Sign in with Google, for people invited by email or to an open invitation link (#28).
- Link a GitHub and a Google account to the same person from My account, and unlink one when two are linked (#28).

### Changed

- In production the logs are JSON, one object per line, with an id per request to follow it (#27).
- The nightly backup runs at 1:30 UTC, before the retention job (#12). Update the server's crontab.

### Security

- A GitHub account is now recognised by its stable id: renaming it keeps its spaces, and whoever takes a
  freed GitHub name cannot enter someone else's account (#28).
- Failed calls to external services no longer log the exception's message, which could carry a garden's
  coordinates or the facts sent to Jev (#27).

## [0.1.0] - 2026-11-05

The first release, for a few invited users.

### Added

- Questions about the vegetable garden in Italian or English: companions and plants to keep apart, when to
  sow and harvest, what to sow now, pest risk, what grows in the garden. Answers come from a curated
  knowledge base with a source for every fact (39 crops, 66 pairs, 24 pests and diseases), and say how sure
  they are (#16, #17).
- When the app is not sure, the question waits for a person of the space, who answers it (#15, #36).
- Shared spaces with owners, members and guests, invitations by link or email (#15, #23, #25, #33).
- The garden: plots, soil, what is planted and when, with the place found by name or by the browser's
  position (#14, #30).
- The weather forecast of MET Norway for the garden, frost and late blight warnings in answers, and a
  morning alert when they apply to what grows (#18, #37).
- Proposing missing facts for a space, or for everyone with a curator's approval (#24, #32).
- Notifications in the app and by email, grouped and outside quiet hours (#26).
- A daily question limit per person (#19).
- Account deletion, data export and a public privacy page (#40).
- Italian and English interface, usable on a phone, light and dark (#31).

[Unreleased]: https://github.com/vincenzofiore/rootology/compare/v0.8.0...develop
[0.8.0]: https://github.com/vincenzofiore/rootology/releases/tag/v0.8.0
[0.7.0]: https://github.com/vincenzofiore/rootology/releases/tag/v0.7.0
[0.6.0]: https://github.com/vincenzofiore/rootology/releases/tag/v0.6.0
[0.5.0]: https://github.com/vincenzofiore/rootology/releases/tag/v0.5.0
[0.4.1]: https://github.com/vincenzofiore/rootology/releases/tag/v0.4.1
[0.4.0]: https://github.com/vincenzofiore/rootology/releases/tag/v0.4.0
[0.3.0]: https://github.com/vincenzofiore/rootology/releases/tag/v0.3.0
[0.2.0]: https://github.com/vincenzofiore/rootology/releases/tag/v0.2.0
[0.1.0]: https://github.com/vincenzofiore/rootology/releases/tag/v0.1.0
