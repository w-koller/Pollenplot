# Changelog

## Unreleased

- A garden can now be started from photos with Claude or Gemini, through your own account with them.
  - Pollenplot numbers up to ten photos at a time and sends them with a prompt it writes. The copies sent carry no
    location, and Pollenplot itself sends nothing anywhere.
  - You copy the answer back, or share it with Pollenplot from the assistant's app. A big garden can be sent in
    rounds, and each round adds to what the earlier ones found.
  - Pollenplot checks each plant the assistant names against its own models, and looks where the assistant pointed
    when its models had found nothing there. Each plant shows whether the models agree.
  - Nothing is added until you have reviewed it. You can rename a plant, change its count or zone, add what the
    models found that the answer missed, and undo the whole import.
  - Care, feeds, pruning and watering then come from Pollenplot's own sourced rules, never from the assistant. A
    summary lists the jobs ahead and what photos cannot show, such as a watering line's flow.
  - It is offered in setup, as "Set up from photos", and in Settings › Add from photos.
- Ask now gives Pollenplot's own answer, with the numbers to call, to more questions about bites, stings and poisoning,
  such as "What should I do for a snake bite?" and "My dog is eating the oleander". Before, some of these went to
  Gemma 4.
  - The numbers in those answers are buttons that open your phone's dialler.
  - More ways of giving an amount of a chemical are caught, such as "a 2% solution", "one teaspoon" and "1:100".
  - Care that Gemma 4 drafts never says a plant is not toxic to pets, or how much of a chemical to use.
- Ask your garden now knows the whole garden.
  - It finds your bee hives, bee hotels, plant problems, compost bins, water features and wishlist, and an answer links to
    them. It knows when each animal was seen, when a hive was last inspected and when a problem was seen.
  - It knows the jobs on the Today card, so you can ask what to do this weekend.
  - "When does it flower?" is about the plant the last answer was about.
  - Answers show bold words and lists, scroll as they are written, and can be selected to copy.
  - Stop works while Gemma 4 is still loading, and a phone whose graphics chip cannot run it uses the main processor
    instead.
- Everyday jobs take fewer presses, and the screens you use most have been tidied.
  - A plant's page has one add button for recording flowers, a harvest, a problem, pruning or pot care. How to grow it
    comes sooner, and its zone and the companions you grow open when pressed.
  - "I watered today" is on a zone's page too. On the Water tab, what is due comes first, and a bar shows how much of the
    soil's water has been used.
  - The Today card can be folded away to show more of the Plot, and "Add from photos" is offered on an empty Plot and in
    its More menu.
  - Pressing a day in the Calendar shows its jobs and weather under the month, and Today brings you back.
  - Photos you review take less room, so the first suggestion is in sight, and open full screen when pressed.
  - The review in "Add from photos" shows zones and plants first, and can select or clear everything at once. A plant in
    doubt stays unticked for you to check.
  - Search can be cleared with one press, and lists your zones or plants before you type. The Wildlife tab can show one
    group of animals, and a plant in the Rhythms tab's year opens its page.
  - Ask can start a new conversation.
  - On a tablet, the Plot's list shows the zone you press beside it.
  - The phone gives a short buzz when you record a watering, confirm a find or resolve a problem.

## 1.0.0

Pollenplot 1.0.0 is the first full release. It keeps a record of your garden's zones, plants, wildlife, bees, bee
hotels, compost and watering, and shows how they fit together. It identifies plants and animals from a photo on the
phone itself, and the photos never leave it. It is written for Australian gardens, with Southern Hemisphere seasons,
Australian native plants and each state's rules.

- A garden from 1.0.0-rc.5 opens in this version with all its records. A garden from an earlier release candidate,
  including one that Android's backup restores, does not open, so the app starts afresh with setup. From this
  version on, every later version opens the gardens and backups of the versions before it.

Since 1.0.0-rc.5:


- Pollenplot has a new look, Field Guide, made like a naturalist's notebook.
  - Leaf green on warm paper, with wattle gold beside it. Banksia rust marks wildlife, and water and flowers keep a
    blue-green and a pink of their own, even with the wallpaper's colours.
  - Large headings, such as each tab's name and a dialog's title, are set in Fraunces, a soft serif. Everything else
    stays in the phone's own font.
  - Cards and sheets have rounder corners.
  - A plant's picture is a clover, and turns into a flower while the plant is in flower.
  - Pages with nothing on them yet show their icon on a cookie in front of a gold sun, and it grows into place as the
    page opens. It stays still when the phone's animations are off.
  - The loading indicator turns from a flower to a clover, the sun and a cookie.
- With large text, a tab's top bar no longer breaks a word in two once it has shrunk. Its title keeps to two lines
  and its subtitle to one. The Plot's small top bar leaves its subtitle out.
- The last row of a list now always clears the add button, as on the Wildlife tab before any animal is recorded.
- About › Licences lists the Fraunces typeface and its licence, the SIL Open Font License.
- The five tabs take on the new look, and colour now says what a thing is about. Plants are leaf green, bees and
  pollination wattle gold, animals banksia rust and water blue-green.
  - The Today card is a page of its own rather than a gold block. Each job has its icon on a dot in its colour, and an
    overdue hive check or a hot day stands out on its own tile in the warning colours.
  - Plants in flower show as flowers on the Plot's zones and in the zone list.
  - Rhythms' cards for the month each take their own colour: honey bees' nectar gold, stingless bees' flowers green,
    pollinators seen rust.
  - The Wildlife tab's counts of birds, insects and the rest are rust, like the animals themselves.
  - The Water tab shows the day's weather on a card of its own, and the warning to water pots before a hot day is in
    the warning colours.
  - Scientific names in lists of plants are set in Fraunces italic.
- With large text, a zone's name on the Plot can take two lines and shrinks to fit, never below its usual size, so
  short zones no longer show only their first letters.
- Pages slide in a little from the side as they open and back the other way, and moving between tabs fades. With the
  phone's animations off, the next page is simply there.
- On a tablet or a large unfolded phone, the tabs' rail shows each tab's name beside its icon.
- The pages of plants, animals, zones, hives, bee hotels, problems, wishes and guides open with their picture large on
  a sun, their name in Fraunces and their scientific name in italic, like a plate in a field guide. The top bar shows
  the name again only once that has scrolled away.
  - A plant's facts are in three groups: Growing conditions, Wildlife and bees, and Size and safety.
  - A plant's picture is a flower while it is in flower. Recording that it was seen in flower today gives a short
    vibration, and the picture turns into a flower.
  - The months a plant flowers are in the pink the Plot uses for flowers.
  - A hive's or a bee hotel's records are added from one button, which opens into the kinds of record, rather than a
    wall of buttons. Each kind of record is grouped on the page.
  - A wish is deleted with a bin icon, as on other pages.
  - A guide opens with its title large and a sentence on what it covers.
- Choices in forms, filters and settings are leaf green once chosen, rather than gold, so gold is kept for bees.
  - Days with jobs in the calendar are leaf green, and your question in Ask your garden is a leaf-green bubble.
  - Notes such as the question about photos from the Atlas of Living Australia are on a plain raised card.
  - A weed the law does not restrict has a plain card, and a restricted one stays in the warning colours.
  - Pools and water tanks on the Plot are blue-green like the rest of the water.
- When reviewing a find, "It is an animal" is now a button like "It is another plant" beside it.
- Setup's welcome shows the four steps ahead as a short list rather than a paragraph.

## 1.0.0-rc.5

- A calendar of every reminder, from the calendar button on the Plot or any tab's More menu. The month shows each
  day's jobs counted and, for the week the forecast covers, its weather with the day's high. A press on a day lists
  its jobs by kind (watering, hive checks, pots, feeding, follow-ups, pruning, bee hotels and compost), and a press on
  a job opens its page, so a day due a prune lists the plants to prune. The to-do list shows this week's or this
  month's jobs. Jobs further ahead are a forecast that assumes each is done on its day.
- Settings › Reminders has "When to remind". Reminders can come each day as before, at weekends, or on days you
  choose, gathering the jobs that can wait for the next of them, or as one to-do list on Monday morning or on the
  first of the month. Watering, hot days for stingless bees and pots before a hot day still come on the day.
- Compost bins, in the Plot's More menu. Each bin goes through three steps: fill it with browns and greens, wait
  while it heats up, cools and cures, then empty it. You say when it is full and nothing more will go in, and from
  then Pollenplot reminds you to turn it every fortnight (or every week or three weeks) and, eight weeks after it was
  filled, to look whether it is ready. A picture of the bin shows what it is doing, with layers settling in, warmth
  rising while it is hot and a seedling once it may be ready, and it stays still when the phone's animations are off.
  A thermometer reading from the middle of the heap tells hot from cooling. The Today card lists the turns due with a
  Turned button, Settings › Reminders has a compost switch, and bins are in search, reports' linked data and backups.
  A garden from an earlier release candidate does not open in this one.
- Settings is easier to read. Each section's rows are rounded tiles with a small gap between them, as the phone's own
  settings draw them, so the five reminder switches no longer run together. The reminder descriptions are shorter, a
  line says the reminders come at about seven in the morning, and a notice offers to allow notifications when they
  are off. Bee and watering reminders, which are set on their own tabs, have rows that open those tabs. The theme,
  scanning, export, backup, location and About screens use the same tiles and headings, and the reminder switches on
  the Bees and Water tabs match them.
- The Plot's Layers button offers two flowering layers beside sun and shade, one at a time as on a map. "In flower
  now" shades each zone by how many of its plants are likely in flower, from their flowering months and the days you
  saw them in flower, and "In flower later" does the same for a month you choose, from next month to six months
  ahead, using last year's sightings too. More flowers make a deeper colour with closer dots, each tile says "4 of 6
  in flower", and the key names each step in words. A zone whose plants' flowering is not known has a dashed edge.
- Pollenplot knows 385 more plants, nearly twice as many as before: the plants BioCAP and BioCLIP 2 most often name
  in Australian gardens and bushland that it had no notes for, among them bracken, sweet pittosporum, Sydney golden
  wattle, coast tea-tree and many garden weeds. Each was written from pages such as PlantNET, the Australian Native
  Plants Society, Gardening with Angus, botanic gardens and state weed pages, and keeps only what those pages say,
  so some say "Not recorded yet" for sun or water. Sizes given as one figure now read "about 2 m", and those given
  only as the largest read "up to 2 m".
- A plant named by BioCAP or BioCLIP 2 that Pollenplot has no notes of its own for now shows what its genus or family
  shares, such as a wattle's sun, water and value to bees, and says that these are the genus's or family's notes. It
  is called by its common name, its weed status in the garden's area is looked up, and Gemma 4 can draft its notes. A
  table of the 8,041 plants the models can name gives each one's genus, family and common name. When a newer
  Pollenplot has a record for a plant saved under a name it did not know, the plant gets that record by itself. The
  plant library shows such plants the same way.
- On a tablet or a wide window, lists keep to a readable width, as the Plot's and the Bees tab's already did. The
  Plot's list keeps its zone cards apart and its other rows together, and the More menu has a line between a tab's
  own choices and the ones every tab has.

- The linked data export says how many of a plant grow in each zone when it was counted zone by zone, as a
  pp:ZonePlanting for each zone beside the plant's total, and whether a recorded problem is a pest, a disease or a
  deficiency (pp:problemKind). Watering lines, with their method, flow and zones, and every watering recorded are in
  the export too.
- Fewer notifications. A model download shows its progress in the notification bar while it downloads and leaves
  nothing behind when it is done; Settings › Models says when it is on the phone. Plants and animals found in photos,
  from scans and from photos you add, share one notification that changes without a sound or buzz and counts every
  find waiting for review, and none is shown while Pollenplot is open, since its screens show the finds.
- A press on a plant in the plant library opens its page: its picture and names, whether it is native or a weed
  where the garden is, its badges and the same fact cards as a garden plant's page, with Add to garden and Save to my
  library. With Add mode on, a press adds the plant straight away, as before; the library opens in Add mode from a
  zone. The list keeps its place when a page or the add screen closes.
- The last step of the first-launch setup offers photos of plants from the Atlas of Living Australia, beside
  notifications and photo scanning, so the plant library does not need to ask later.
- The setting for a plant added to more than one zone is now called “Plants in more than one zone”, and its choices
  are plainer: “Keep as one plant”, “A plant in each zone” and “Ask me each time”, each saying what it makes and what
  it suits.
- Going back from a zone's edit screen with changes not saved, by the Back button or the back gesture, asks whether
  to save them. Save keeps them, Don't save leaves without them, and pressing outside the question stays on the screen.
- A plant found in a photo can be added as several plants. Its review card asks how many there are, as the Add sheet
  does: one number for one zone, and for several zones a count for each zone or a total. The message after adding it
  names the number when there is more than one. A find added to several zones as one plant used to count one in each
  zone; it now keeps the number the card shows.
- Recording a problem knows six diseases as well as the pests: powdery mildew, downy mildew, grey mould (botrytis),
  anthracnose, late blight and myrtle rust, each from a state government page. Settings › Models has a fourth model,
  Plant problems, offered once accurate identification is on the phone. With it, a photo added to a problem is
  looked at, and the problems it looks like are offered as “Looks like” chips, each marked likely or possible, or
  the screen says no problem was found. You still choose what to save. The model is a 264 KB download.
- Setup and Settings › Models offer BioCLIP 2 beside BioCAP as “More accurate identification”, for high-end phones.
  BioCLIP 2 names more Australian plants and animals, and Pollenplot uses it in place of BioCAP while it is on the
  phone. The ⓘ button beside “For high-end phones” says it is best on a recent top-of-the-range phone with 8 GB of
  memory or more, and a phone with less memory is warned before it downloads. The models' descriptions are shorter.
- Accurate identification pack 4 looks at a photo more than twice as fast. Its model now works with whole numbers
  inside, which took a look from 151 ms to 63 ms on a recent phone, and on 1,029 Australian photos it names species as
  well as pack 3 did (52% first and 78% in five). Nothing else in the pack changed. It is about 142 MB, and the old
  pack is removed from the phone once the new one is on it.
- The Plot looks more like a garden. A zone with plants in flower now has a coloured edge and says how many are in
  flower, from their flowering months and the days they were seen in flower in the last month. Plants on a tile
  overlap as a bed's plants do, the ones with your own photo first, and grow on a roomy tile. Zones and structures
  have a soft shadow, stronger while one is chosen or dragged. Every zone shows its kind by its icon alone.
- The Plot has a Layers button, as a map has, with a sun and shade layer. While it is on, the zones turn one plain
  colour and their sun or shade lies over them in its own colour, with shade hatched as well, a key on the plot and
  the sun's icon on each tile. A zone without a sun setting has a dashed edge. “Plot appearance” sets which side of
  the plot faces north for a north arrow.
- The graveyard, in the Plot's More menu and at the end of the Plot's list, holds every plant that died or was
  removed, the most recent first. Each says when it ended, where it grew, how long it lived and how much history it
  keeps: photos, days in flower, harvests, problems and care records. Choosing Died or Removed in a plant's Edit sheet
  keeps the day, today unless another is chosen. A dead plant's page opens on that, with “Bring it back to the
  garden”, and keeps its history without asking for more. Reports list the graveyard apart. A garden from an earlier
  release candidate does not open in this one.
- A press on a plant's picture in the plant library opens it over the whole screen, with a larger copy of the photo
  and its credit. Two fingers zoom in. Your own cut-outs open the same way.
- Weeds recorded near the garden show a small stack of up to three photos in place of the photo icon, when you have
  agreed to fetch photos. The Weeds screen asks, as the plant library does, and says where the photos come from;
  Compare credits each one. The setting is now named “Photos of plants from the Atlas of Living Australia”.
- A plant added to more than one zone is counted either zone by zone or as a total. Counted zone by zone, each zone
  has its own number, the plant's page says how many grow where, as “Front (2), Back (3)”, and the watering plan uses
  each zone's own number. Given a total, Pollenplot shares it evenly between the zones. A plant added as a plant in
  each zone is counted zone by zone. A plant's count is now how many there are in all. A garden from an earlier
  release candidate does not open in this one.
- A chosen zone or structure has a handle on each of its four corners, and a drag on any of them resizes it from that
  corner while the opposite corner stays. Move and resize also grows or shrinks a zone from its left and top sides.
- A structure moves under the finger every time it is dragged, with the place it will land outlined and the distance
  shown, as a zone does. Before, only its first drag after it was added followed the finger.
- The plant library, in the Plot's More menu, lists every plant Pollenplot knows, to browse or search. When you
  choose to show photos, it fetches one for each plant from the Atlas of Living Australia the first time the plant
  is shown, keeps it on the phone, and credits it; only photos whose licence asks for a credit alone are used, and
  only the plant's name is sent. A press adds a plant to the garden.
- “My library” in the plant library holds every plant you have added to your garden, and plants you save there. With
  “Select”, several plants are added to one or more zones together, saved, or removed from your library.
- “Add a plant to this zone” on a zone's page offers the plant library, a photo taken now, or photos from the
  gallery. Each offers that zone first.
- The Plot can show what is built in the yard. “Add a structure”, in the Plot's More menu and on the editing toolbar,
  adds a house, shed, garage, greenhouse, swimming pool, aviary, pen, deck, paving, driveway, water tank or compost
  bay, as a rectangle or an oval. A structure is moved and resized like a zone while the layout is edited, holds no
  plants, and is drawn in the report's plan of the Plot. The list view names each one.
- “Plot appearance”, in the Plot's More menu, sets the colour of the ground (grass, soil, sand, paving or the app's
  own) and whether the grid lines show while the layout is only looked at. They always show while it is edited.
- A plant can be added to several zones at once, from a photo's card or by name, and a plant's zones can be changed
  in its Edit sheet. With more than one zone chosen, Pollenplot asks whether that is “One plant in many zones”, a
  single record with its care kept once, or “One plant in each zone”, a record of its own in each. A setting, also
  asked in setup, answers for every plant so that the question is not asked again. A plant in several zones counts
  its number in each, is in each zone's list, and is watered and fed with each. Adding several finds at once still
  goes to one zone.
- A sighting can say several things the animal was doing and several plants it was on. “Not sure” and “None” stand
  for choosing nothing: pressing one clears the others. Each behaviour and plant is a statement of its own in the
  linked data, and the Darwin Core file joins the behaviours with “ | ”. A garden from an earlier release candidate
  does not open in this one.
- A find that has been added or dismissed leaves the Identify results and the Review queue, and a message says what
  happened, with “Open” for the plant or “Undo” for a dismissal. The next find is then at hand, and when the last one
  is decided the screen closes and the Plot shows again. Before, each decided card stayed and the way back took
  another press. Away from home the cards stay as they were.
- Editing a plant says “Your changes are saved”, and the plant's page shows its planted day and a status other than
  Growing, which it did not show before, so an edit to them looked as if it had not been saved. The Edit sheet opens
  at its full height and stays above the keyboard, so “Save changes” can always be reached, and it says why when a
  plant with no known species needs a name. Edit facts stays above the keyboard too.
- Every tab has a More menu. It holds “Ask your garden” and “Guides”, and on the Plot also “Edit layout”, the
  Wishlist, Review and Weeds, so the review queue and the weeds are reachable with nothing waiting. The Plot's top
  bar has fewer buttons, and they no longer move.
- “Guides” lists every guide page in one place, under the part of the garden it is about.
- The Bees and Water tabs have the same + button as the Plot. On Bees it adds a honey bee hive, a stingless bee hive
  or a bee hotel from any section, and on Water it adds a watering line. The Wildlife tab's + menu can add a plant.
- On a wide screen, the pages of a plant, a zone, a hive and a hotel, and the Rhythms, Bees and Water tabs, keep to a
  readable width.
- Erasing a plant, a zone, a care record or a day in flower is worded “Delete”, as everywhere else, and the plant's
  question says that its status can be changed if its records are to be kept. The screen that “Make a report” opens
  is named “Reports and export” in Settings too.
- A plant, zone, hive, hotel or problem that was deleted says so when a link to it is followed, as does a guide page
  that is not there. Before, the page was blank.
- A plant the knowledge base does not have can be given a pot.
- “Log a problem” is now “Record a problem”, as the other records are worded.
- The Plot is easier to lay out. “Add a zone” is in the + menu. The view follows a new zone, and a zone moved out of
  sight with the buttons, and shows the plot again after the phone is turned. Moving or resizing a zone shows a
  message with Undo. The resize handle takes touches over 48 dp, a press on empty canvas lets go of the chosen zone,
  and the readout says when a zone would lie over another.
- A zone's preview stays open when the finger lifts. It has “Open zone” and “Move and resize”, and each plant in it
  opens that plant.
- A zone on the Plot shows a bell when jobs are due in it today, and “+3” when it has more plants than fit.
- The Plot has a scale bar, half-metre grid lines when zoomed in, and leaves room for its buttons when it shows the
  whole plot, so the + button no longer covers a zone.
- While “Move and resize” is open, its Done is the only one on the screen, and it leaves the layout being edited.
- The Today card does more than point. A watering that is due has a “Watered” button and a pot's flush a “Flushed”
  button, which record the job on the spot. A hive check opens that hive, a hotel to clean opens that hotel, a feed
  opens the feed form for its zone, and a prune opens the pruning form.
- Presses that save at once can be taken back. “I watered today”, “Cleaned today”, removing a care record, dismissing
  several finds and marking a problem resolved each show a short message with Undo.
- A plant that is flowering now can be recorded from its own page. The new “Seen in flower” card has “Seen in flower
  today” and “Another day”, lists the days of the last year, and removes one recorded by mistake. Before, only the
  switch on a review card could say a plant was in flower. Plants the knowledge base does not have get the card too.
- Finds added several at once take what each “In flower” switch says. Before, they took the models' guess.
- A plant's Edit sheet records the day it was planted, which pot care counts from.
- A photo in a plant's history can be made the plant's picture, and “This is another plant” moves a photo added to
  the wrong plant, with the day it showed that plant in flower.
- Recording or removing a day in flower, and moving a photo, show a short message with Undo.
- The days a plant was seen in flower are in the exported linked data, as observations of the plant.
- Accurate identification pack 3 knows what each species looks like. For 7,931 of its 13,644 species it holds a
  prototype made from photos of that species taken in Australia, beside the description it had before. On 1,029
  Australian photos by other photographers, the right species came first for 51%, up from 45% with pack 2, and among
  the first five for 78%, up from 74%. For plants it came first for 47%, up from 39%. The pack is about 142 MB, and a
  look takes as long as before. The old pack is removed from the phone once the new one is on it.
- The prototypes were made from 70,780 photos that iNaturalist's observers shared under CC0 and CC BY 4.0. The pack
  holds a list of every photo with its photographer and licence, and About names iNaturalist under Sources.
- A review card says plainly how to correct it. “It is another plant” opens a search of the knowledge base and of
  every plant the models can name, and a name Pollenplot does not know can be used as it was typed. “It is an animal”
  looks at the find again as a bird, insect or other animal, and “It is a plant” does the reverse.
- Pollenplot remembers what you said a find is. When the models put the same wrong name first again, the name you
  chose comes first, and a name turned down twice as not a plant counts for half as much.
- A plant added under the wrong name can be changed from its Edit sheet with “Change what this plant is”. Its photos,
  notes and nickname stay with it.
- An animal found before the accurate pack was installed keeps animal names when the pack looks at it. Before, it was
  given plant names.
- One plant gives one card more often. Finds that lie over each other are made one when the models as good as agree:
  one names a plant among the other's first suggestions, or both name the same genus. Finds are compared again after
  the accurate pack and Gemma 4 have looked at them.
- When a photo of one plant still gives several cards, “This photo shows one plant” under the photo keeps the surest
  one, with the others' suggestions after its own.
- Adding plant photos from the phone asks whether each shows one plant or a garden bed. One plant is the first
  choice.
- A photo is kept once. The same picture added twice, or added and later found by the gallery scan, gives its plants
  once.
- The live suggestions on the camera hold steady while the camera is still. Each name's score is averaged over the
  last few frames, a name appears and leaves at different levels, the first name changes only when another has
  clearly led it for two frames, and one blurred frame no longer clears the list.
- The quick models are shown the square in the middle of the frame, as the guide on the camera shows it. Before, the
  middle of a photo that is not square was squashed to fit.
- Identification is now measured. The models' answers for 1,035 Australian photos of known species are kept with the
  tests, and a change to how suggestions are made fails the tests when it names fewer of them
  (`tools/models/evaluation.md`).
- With the accurate pack, BioCAP's suggestions stand in place of the quick model's. The quick models rarely know an
  Australian species, and mixing their guesses in pushed the right plant out of the list. With the pack, the right
  plant is now among the first five suggestions for 70% of the plant photos, up from 60%, and first for 41%, up from
  37%.
- A photo of one plant is looked at three ways by BioCAP (the middle of the frame, the whole middle square and a
  closer look), taken together.
- When Pollenplot is unsure of the species but sure of the genus, the card says so, as in “This is very likely a
  Grevillea.”
- The words Likely, Possibly and Unsure mean more. They now follow BioCAP's own belief, and “Likely” was right for
  about seven photos in ten.
- An animal already recorded in the garden is a likelier answer for the next photo, as a plant growing in it is.
- The results say which model the suggestions came from, and offer the accurate pack when it is not on the phone.
  Without it, the quick model put the right plant first for 7% of the plant photos.
- The database has changed, so this version does not install over 1.0.0-rc.4 and keep its records. Please install it
  afresh.

## 1.0.0-rc.4

- A release candidate no longer closes on launch when Android's own backup has restored an earlier candidate's
  records on installing it again. Those records cannot be opened by this version, so the garden starts afresh with
  setup, as after a fresh install.
- The Plot's top-bar buttons appear once its zones have loaded, so no button moves along the bar as the screen opens.
- The database is the same as in 1.0.0-rc.3, so this version installs over it and keeps its records. A phone that
  had an earlier release candidate, or that restores one from Android's backup, starts afresh with setup.

## 1.0.0-rc.3

- The Plot has no edges. Zones can be moved anywhere, including above and to the left of where the first ones were
  placed, and new zones go beside the others. A grid shows every metre, with a stronger line every 5 m, and while the
  layout is edited a dashed line marks the part of the yard laid out so far.
- While the layout is edited, any zone can be dragged without choosing it first. The place it will snap to is drawn as
  it moves, with how far it moved or its new size, and the view pans when a zone is dragged to the edge.
- The Plot has zoom in, zoom out and Show the whole plot buttons.
- Holding a zone on the Plot shows a preview of it: its plants, its next watering, its badges and the animals seen
  there. Lifting the finger closes it, and screen readers open it with the zone's Preview zone action.
- A photo from the camera is read as one plant, the one in the middle of the frame, and gives one card. The Garden bed
  choice looks for each plant in the photo, as photos from the gallery are.
- A plant found several times in one photo gives one card. Finds of the same species are made one wherever they are in
  the photo, and an unsure find inside a stronger one is taken as part of it. A photo gives at most four cards.
- In flower starts switched off unless there is a sign of flowers. The accurate pack's BioCAP looks for flowers when
  the pack has its flower vectors. A plant that does not usually flower in the month the photo was taken starts as not
  in flower. Otherwise flower colours in the middle of the cut-out count, and sky, mulch, soil and pots no longer do.
  The card says why the switch started where it did.
- Accurate identification pack 2 adds BioCAP's flower vectors. Older packs are removed from the phone once a newer one
  is due.
- `docs/sharing.md` proposes how a household could share one garden.
- Gardens in the Northern Hemisphere see flowering months six months on from the knowledge base's Southern months,
  on the plant page, in the review cards' flower note, in reports and in the assistant's facts. A photo taken there is
  no longer called out of season by the Southern months.
- The Overwatering risk badge shows on a plant that shares a dripper, drip line, spray or sprinkler line with a plant
  that needs three times as much water or more.
- Settings has a Battery saver row. It says whether the phone holds Pollenplot back to save battery, which can delay the
  morning reminders and photo scans, and opens the phone's battery settings.
- The README describes what the app sends online, each permission, the optional downloads and known limits.
- Identify a plant away from home, from the Plot's add menu or the Wishlist. Each find says whether it is native to
  your state, a weed in your area, or not on your area's weed lists, with the sun and water it needs. Save it to the
  wishlist or let it go. These finds never wait in the Review queue, and a photo with nothing saved from it is deleted.
  Plants in your garden and plants recorded near it get no boost in these photos.
- The Wishlist, opened from the Plot, keeps plants you would like to grow: where you saw each one, its price, the zone
  it might go in and the badges that zone would gain, and notes. Plant it adds the plant to that zone and marks the
  wish planted. Wishes are in search, reports, backups and the JSON-LD export.
- A weed's plant page, its card in review and the Weeds screen show native alternatives for your state, from the
  Grow Me Instead booklets, each with Add to wishlist and a link to its booklet.
- Settings and the setup ask whether cats or dogs live at home. Then plants toxic to pets show that badge first, and
  Pollen Rhythms leaves them out of its suggestions.
- Identify has Choose from photos, for a photo on the phone or in a cloud album the photo picker shows, such as Google
  Photos. It also works when the camera is not allowed.
- Photos added with Add plant photos give back the app's access to them once they have been looked at.
- A plant's page shows the photos it was found in, the newest first, each with its date, how sure the models were and
  what else they suggested. Choosing one opens the photo with the plant outlined.
- The Flowering card shows the months a plant was seen in flower in the last year under the months the knowledge base
  expects.
- Review's Add to another plant adds a find to any plant in the garden, plants of the same kind first.
- Edit facts on a plant's page corrects its light, water need, frost tolerance, soils, feeding, flowering months, height
  and width for every plant of that species. Corrected facts are marked Your correction, and the badges, calendar,
  watering, search and the assistant use them. Each can go back to the knowledge base. Corrections are in backups and
  the JSON-LD export as your own statements.
- A potted plant's page has a Pot card: its size, material and potting mix, and when it is due a flush (about every
  four months, as the University of New Hampshire Extension advises) or a look at repotting (every two to three years,
  as Scotts' Australian guide suggests). Record care keeps repotting, potting up, root pruning, topping up and flushing
  in the plant's history. Pots due show on the Today card and in a morning notification, which Settings can turn off.
- A zone holding a plant with pot details counts as pots before a day of 35 °C, whatever kind of zone it is.
- Record a feed, from the Plot's add menu or a zone, keeps the product, the zones it went on, the day and the amount
  as you measured it; Pollenplot never suggests an amount. The list starts with five products whose analysis comes from
  the maker's page, and you can add your own. Each zone shows when it was last fed and with what.
- A product with more than about 4% phosphorus asks first before it goes on a zone with grevilleas, banksias or other
  Proteaceae, as an Australian Native Plants Society article advises.
- Zones with citrus are due a feed every six weeks from spring to autumn, as Gardening Australia's Citrus Care advises,
  on the Today card and in a morning notification. Settings can turn this off, and can turn on your own reminder to
  give a conditioner before a day of 35 °C.
- Log a problem on a plant's page: a pest from a short catalogue (aphids, soft scale, mealybugs, whitefly, two-spotted
  mite, citrus leafminer and snails, each described from a state government page that the problem links), or
  something else by name, with a photo and notes. Pollenplot does not diagnose from the photo.
- Record a treatment and when to look again (seven days unless you choose otherwise, Pollenplot's own choice). Before
  a spray, it asks first when plants nearby are likely in flower, with BeeAware's advice to spray in the evening.
  Follow-ups due show on the Today card and in a morning notification. Problems are in search, backups and the JSON-LD
  export.
- Pollen Rhythms shows the months each group of bees finds nectar and the months it finds pollen, and names the lean
  months, when only a little is in flower.
- A zone's page has a Habitat section: its canopy, midstorey and understorey, worked out from its plants' growth forms,
  the mulch or leaf litter, rocks and logs and dense shrubs marked on it, and its water. Each shows as present or
  missing, after NSW Environment's Backyards for nature. Water for wildlife, such as a bird bath, pond or water for
  bees, can be added to a zone, with when it was last cleaned, and other zones say how far it is to the nearest water.
- A zone with all three layers gets the Layered habitat badge.
- A zone's page lists the honey bee hives, stingless bee hives and bee hotels kept in it, and the months its plants
  give each group of bees nectar and pollen. A zone with honey bee hives asks for water while the yard has none, as the
  bee Code of Practice does. The Plot's tiles show a hive or hotel kept in a zone.
- The Wildlife tab has a Wildlife corridor summary of the layers and features anywhere in your yard.
- Water features are in search, backups and the JSON-LD export.
- A plant's page records what was picked from it, with the weight, how many, a rating out of 5 and notes on the taste,
  for plants with something edible and for plants in a veg patch or orchard. It adds them up by season and says the
  months anything was picked. Harvests are in reports, backups and the JSON-LD export, and their notes never go to the
  assistant.
- A plant's page has a Pruning card: when to prune and the page that says so (roses in July and August after
  Centennial Parklands, citrus after harvest after WA's Department of Primary Industries and Regional Development, and
  grevilleas, bottlebrushes, paperbarks, native rosemaries and native fuchsias after flowering, after the Australian
  Native Plants Society), when it was last pruned, and Record pruning. A plant falls due in its pruning months until a
  prune is recorded, on the Today card and in a morning notification. Pruning months can be set in Edit facts.
- Every tab's top bar opens search. Results can be narrowed to one kind of record or to the records in one zone, and
  search also finds the notes of hive inspections, stingless hive logs, hotel observations and harvests.
- A report opens with a short summary of the garden, and its new Tasks part lists the hive checks, feeds, pot care,
  follow-ups and pruning due as it is prepared. A report can be shared with another app as a PDF or a spreadsheet as
  well as saved, and the Bees and Water tabs open a report with their own parts chosen.
- The database may change between release candidates until 1.0.0. Please uninstall an earlier release candidate before
  installing this one, because its records and backups do not open in this version.

## 1.0.0-rc.2

- A setup when Pollenplot is first opened: set where your garden is, download the identification models (accurate
  identification first), tick the kinds of zone you have and name them, then allow notifications and photo scanning.
  Every step can be skipped, and Settings › Set up again opens it later. Gardens that already have zones or a location
  skip it.
- The Review queue can be cleared at once: Select, then choose all plants or all wildlife, or tick single finds, and
  dismiss them or add them to one zone with the suggestion shown on each card. A plant already growing in that zone
  gets the photo rather than a second plant.
- Add plant photos on the Plot says that those photos are searched for plants. The Wildlife tab has Add wildlife
  photos, which asks what kind of animal the photos show, so photos from the gallery are identified as animals even
  without the accurate pack.
- About links to Pollenplot's source code on GitHub and can share a link to download the app.
- The back gesture no longer shrinks the whole window while you swipe.
- The notification for several added photos with nothing in them shows how many there were.

## 1.0.0-rc.1

- The app's frame, built with Material 3 Expressive: the Plot, Rhythms, Wildlife, Bees and Water tabs, an add menu
  on the Plot, Settings with the theme and wallpaper colours, and About › Licences.
- The Bees tab keeps European honey bees, Australian native bees and bee hotels in separate sections.
- Seasons and months for both hemispheres, ready for flowering calendars and hive tasks.
- A knowledge base of 178 plants for Australian gardens (natives, exotics, edibles, weeds and lawns), with genus and
  family facts that fill gaps, and 30 companion pairings marked as traditional advice or with some evidence.
- The Plot: a canvas of your yard's zones that you can pan, zoom and lay out on a 50 cm grid, with buttons for moving
  and resizing, a list view, and badges for weeds, mixed thirst and pollinator hotspots.
- Plants by name, each with eco-role badges and a page of requirements: light, water, soil and feeding, compost,
  wildlife, forage for honey bees and native bees, flowering, size, safety and companions.
- Search your garden, and every record stored with a UUID that the JSON-LD export uses as its identity.
- Settings › Your garden: the state or territory, which decides what counts as a local native and whose weed rules
  apply.
- Identify with the camera: live suggestions while you point the phone at a plant, then every plant found in the
  photo with its cut-out, the model's suggestions and how sure it is. Add each one to a zone, add the photo to a plant
  you already have, mark it as not a plant, or search for the right plant. Flowers in the photo are recorded for
  Pollen Rhythms, and photos with no plant in them are not kept.
- Plants show their cut-out from a photo on the Plot, in lists and on their page.
- The quick model, AIY Plants V1, runs on the phone with LiteRT and is checked against its published SHA-256 when the
  app is built. Nothing is sent off the phone, and the app contains no Google Play or Play services libraries.
- Add photos: choose photos with the system's photo picker, which needs no permission. Pollenplot looks for plants in
  them in the background and shows how far it has got in the Review queue.
- Photo scanning, off until you turn it on in Settings › Photo scanning: Pollenplot looks for plants in new photos in
  the camera's album or the albums you tick, and in photos from up to a year before. It runs when the battery is not
  low, carries on where it stopped, and tells you when it finds plants. With access to only some photos, it says how to
  allow all of them.
- The Review queue: plants found in photos wait here, with a count on the Plot and a notification that opens it. The
  zone offered for each plant is where the photo's other plants went, or the zone you chose last.
- Search by meaning, an optional 34 MB download in Settings › Models: search also offers plants and zones related to
  what you typed, such as lantana for "poisonous to dogs". The text model runs on the phone with ONNX Runtime and is
  checked against its published SHA-256 before use.
- Search finds other forms of a word, so "weeds" finds a weed.
- Settings › Garden location: search for your suburb or postcode, or use the phone's approximate location. Pollenplot
  rounds the location to about 1 km before it sends it anywhere, and finds your council area and state from it.
- The Weed identifier: each plant's weed status where you live, from your council's weed list (Brisbane City Council
  for now), the Weeds of National Significance and the National Alert List for Environmental Weeds. A plant that is a
  weed has a Weed card with its legal status, what the rules ask of you, whom to report it to, how often it has been
  recorded within 10 km, the council's control methods and links to the council, Weeds Australia and your state's
  weed agency. Suggestions on review cards carry a weed warning before you add them.
- The Weeds screen, from the Plot: the weeds in your garden and the weeds recorded near it on the Atlas of Living
  Australia, a Check a weed camera, and Weeds Australia's identification key. The lists are kept on the phone, so
  checking a plant works offline, and they are brought up to date once a month on Wi-Fi.
- Compare: a plant beside recent photos of it recorded in Australia on the Atlas of Living Australia, each credited
  to its photographer under its licence, with what the council's list says to look for. It opens from the Weed card,
  from a suggestion that is a weed, and from the weeds recorded near the garden.
- A Weeds near you notification when a weed the law restricts, or a national list names, is newly recorded near the
  garden. Tapping it opens the Weeds screen.
- Identification gives plants recorded near the garden a small boost, smaller than the one for plants already in it.
- The Weed finder, for gardens in Brisbane: the council's weed list narrowed by type, flower colour and leaves, as the
  council's own identification tool does. Opened from Check a weed, the photo's suggestions come first.
- About › Data sources credits Brisbane City Council, the Atlas of Living Australia, Weeds Australia, Open-Meteo and
  each state and territory's weed agency.
- Identify animals with the camera: choose what you are photographing, such as a bird, insect, spider, frog or
  fungus. AIY Birds V1 and AIY Insects V1 run on the phone for live suggestions of birds and insects, checked against
  their published SHA-256 when the app is built.
- An animal knowledge base of 82 animals and fungi found in Australian backyards: what each does in a garden, the
  plants it uses, what it needs, what to know before going near it and, where the law asks something, what to do,
  with the official page. Fire ants must be reported in Queensland and New South Wales, for example.
- Sightings: an animal found in a photo is added as a sighting, with its zone, the plant it was on and what it was
  doing, instead of as a plant.
- The Wildlife tab: the species seen in your yard each year by group, how many are native and how many are new, the
  months they were seen in, the animals to know about, such as venomous spiders and animals to report, and the latest
  sightings. Each animal has a page with what Pollenplot knows about it, the plants it was seen on and every
  sighting, and each sighting can be changed or deleted. Sightings can also be added by name, without a photo.
- Each zone's page lists the wildlife seen in it, and a zone where frogs have been seen gets a Frogs seen badge.
- Each plant's page lists the animals seen on it in your yard and the animals that use it, garden pests marked.
- Garden pests seen in your yard come with what they do, what helps, and the animals in the knowledge base that eat
  them, such as ladybirds and hover flies for aphids. When no birds, insects, frogs or reptiles have been seen this
  year, the Wildlife tab has ideas for bringing them into the yard.
- The accurate identification pack is published: BioCAP and 13,644 plants, animals and fungi found in Australia, a
  127 MB download in Settings › Models. On 627 research-grade photos from Australia it names the species first 44% of
  the time and among its first five 72% of the time, and puts the closest species in the right group 96% of the time.
- With the accurate pack, a photo you add or one the gallery scan looks at again while charging is looked at for
  what it shows: a photo of a bird, frog or other animal becomes a sighting to review instead of a plant, and the
  notification counts animals and plants apart.
- A suggestion the knowledge bases do not have is shown by its common name from the accurate pack, with its scientific
  name below, and a sighting of it keeps the scientific name for the records.
- Recorded near you, on the Wildlife tab: the animals recorded most often within 10 km of the garden on the Atlas of
  Living Australia, a group at a time, with those seen in your yard marked. Identification gives them the same small
  boost as plants recorded nearby. They are brought up to date with the weed lists.
- The garden assistant, an optional 2.6 GB download in Settings › Models: Gemma 4 E2B runs on the phone with LiteRT-LM
  and answers questions about a plant or animal from its page, using the knowledge bases and its cut-out, and about
  the whole garden from search, citing the records it used. Nothing you ask leaves the phone.
- For a plant the knowledge base does not have, Gemma 4 can draft its care: light, water, tolerances, soils,
  flowering, size and toxicity to pets, each checked against the allowed values. The draft is always marked as written
  by Gemma 4, can be kept or removed, and never becomes part of the knowledge base.
- Second opinions from Gemma 4, in Settings › Photo scanning: while the phone is charging and not in use, Gemma 4 looks
  again at finds the other models were unsure of, and its choice counts as one vote among theirs.
- Questions where a wrong answer could hurt someone never reach Gemma 4: bites and stings, poisoning, eating anything
  identified, chemical amounts, signs of notifiable bee pests, handling dangerous animals and injured wildlife get
  Pollenplot's own answer, with the number to call: 000, the Poisons Information Centre, the Exotic Plant Pest
  Hotline, or each state's wildlife rescue service. An answer that gives a chemical amount anyway is replaced by the
  label's.
- Honey bees, on the Bees tab: your European honey bee hives with their zone, apiary and its registration number,
  kind of hive, boxes, the queen's year and marking colour, and status. A hive's page shows
  what it is due for and everything recorded for it: inspections (the queen and eggs, the brood, temperament, frames of
  bees and stores, queen cells, signs of pests and disease and what you did), mite checks with mites per 100 bees or
  per day, treatments, feeding, harvests, and colony events such as swarms, splits and requeening.
- Hive reminders follow the Australian Honey Bee Industry Biosecurity Code of Practice: an inspection every fortnight
  in spring and summer, or every week or 10 days if you choose, and every six weeks in autumn, a brood check three
  months after the last, and a mite check in spring, summer and autumn, or every month where Varroa mite is
  established. A check that is overdue says so in words and with an icon.
- In Queensland, which asks for a mite check every month with each check reported on its Bee 123 form, mite checks
  are monthly unless you choose otherwise, and the mite check form links the Bee 123 form.
- A notification on the morning a hive check falls due, on its own Hive tasks channel, opens the Bees tab. Each check
  is told about once, and again only when it next falls due. The reminders can be turned off in the honey bee section.
- An inspection that notes sunken or perforated cappings, ropy brood or twisted larvae explains that these can be signs
  of foulbrood, which must be reported, and asks you to keep the hive's frames and equipment away from your other
  hives until you have spoken with your state or territory.
- The honey bee section links to the Code of Practice and to your state or territory's beekeeper registration page,
  and hives can be found in search.
- Native bees, on the Bees tab: stingless bee hives with their bees, box, where they came from, zone and the way the
  entrance faces, and records of each hive's weight, the bees coming home in a minute, honey, splits and budding,
  pests, swarms, moves and protection from heat and cold. The section also lists the native bees seen in the yard this
  year, from the Wildlife tab's sightings.
- Warnings before hot days: while there is a stingless bee hive, Pollenplot looks at Open-Meteo's forecast for the
  garden each morning and warns on the day before and the day itself when it is forecast to reach 38 °C, or 35 or
  40 °C if you choose. The warning opens the guide's page on cooling a hive.
- The native bee guide: stingless bees, looking after a hive, swarms and pests, splitting and budding, and solitary
  native bees and how they nest, from Cumberland City Council's Keepin-A-Hive guide, Aussie Bee, the Australian
  National Botanic Gardens and Business Queensland.
- Bee hotels, on the Bees tab: each hotel with its zone, the way it faces, its height and its sections, each with its
  material, hole width and depth, and number of holes. Looks at a hotel record the holes sealed with each kind of seal,
  the busy holes, what came out and any pests, and upkeep records cleaning out, new paper liners, freezing nests and
  moving. Who sealed it? says who is most likely inside from what a nest is sealed with, and in spring a hotel not
  cleaned out in six months says so.
- The bee hotel guide: building a hotel, who uses one, and pests and keeping a hotel clean, from Aussie Bee's Bee Hotel
  Guide.
- Pollen Rhythms, the Rhythms tab: what the garden's flowers offer honey bees, stingless bees and solitary bees in
  each month, drawn as three lanes and read aloud as sentences, with how the measure is worked out. Honey bees count
  mass-flowering trees and shrubs most, and the native bees count the variety of flowers. Each group's gaps come with
  plants from the knowledge base that would fill them, natives of your state first and never a weed. The tab also
  shows what is flowering now and next month, and each plant's flowering through the year, expected and seen in
  photos.
- This month, at the top of the Rhythms tab: the rich nectar flowering for those who keep honey bees, what stingless
  bees are foraging on for those who keep them, pollinators seen on the garden's flowers in the last month, and
  plants that flowered at least a week earlier or later than last year.
- Watering, the Water tab: watering lines, each with how it waters, its zones and its flow, and the zones watered by
  hand. Each gets a plan from Open-Meteo's weather for the last week and the next: when watering is due, for how many
  minutes or how many litres, and how much of the water the plants' roots can readily reach they have used. The plan
  keeps a daily soil-water account as FAO Irrigation and Drainage Paper 56 describes, with readily available water by
  soil from the Tasmanian Institute of Agriculture, and its page says which figures are Pollenplot's own estimates.
  I watered today records a watering. The weather is kept for when the phone is offline.
- A line that waters plants of very different thirst says which plant would get several times what it needs from
  drippers of the same size, and suggests a smaller dripper or capping it.
- A notification on the new Watering channel on the mornings when a line or a zone is due for watering.
- Watering times, in the Water tab: the hours watering is planned for, from 5:00 am to 9:00 am until you choose
  others to suit your water authority's rules. Plans and reminders say when to water, and each line and zone lists the
  waterings coming up in the forecast, marking the ones good rain may do instead.
- A spray or sprinkler line that puts water on faster than its soil takes it in, by FAO's figures for loam and clay,
  says so. Once you time how long it runs before water pools, its plan splits each run into shorter runs with 30
  minutes to an hour between them, as the US EPA's WaterSense programme describes.
- Pots before a hot day: when tomorrow is forecast to reach 35 °C or more, the Water tab, the Today card and the
  morning's reminder say to water the pots deeply that morning, until water runs out of the bottom, as the
  University of California's Agriculture and Natural Resources advises. The 35 °C is Pollenplot's own figure.
- The Plot's zones show when each is next watered, and a zone's page says which line waters it, when it is next
  watered and which of its plants get far more than they need.
- The Today card, at the top of the Plot: the waterings due today, honey bee hive checks due or overdue, a hot day
  for stingless bees, bee hotels worth cleaning out this spring, the finds waiting for review and the weeds in the
  garden. Each line opens where it is done.
- The garden report, in Settings › Export data: zones and plants, wildlife, Pollen Rhythms, honey bees, native bees,
  bee hotels and watering, for the last month, 3 months or 12 months, saved as a PDF on A4 pages or as an Excel
  spreadsheet with a sheet for each table, its header row fixed with filters, and numbers and days that sort.
- The garden report's PDF draws the Plot to scale and shows each plant's cut-out with its name, unless you leave the
  pictures out, and its table columns are never narrower than their longest word.
- Settings › Export data saves a copy of your records as files: all of them as JSON-LD, and the sightings as a Darwin
  Core table that biodiversity portals take in, with the garden's place rounded to about 1 km.
- Large text: with the phone's text at up to twice its size, tab names stay whole, choices such as the Bees
  sections stand one above the other rather than being cut short, plant names in lists keep the width with their
  badges under them, Pollen Rhythms puts each name above its months, and a fact's genus or family tag moves under its
  heading. Above the canvas, the Today card takes part of the Plot at most and scrolls inside.
- Every button and control on the main screens has words for a screen reader, and a test checks it.
- Settings › Backup and restore: one file that holds every record, the photos and cut-outs they show, the garden's
  settings and all the records as JSON-LD. With a password, the file is encrypted with AES-256-GCM under a key made
  from the password, and a backup that has been changed or cut short is refused. Restoring reads and checks the whole
  file first and says what it holds, then replaces the phone's records only once you confirm; if they cannot all be
  written, the phone keeps its own. The downloaded models and the photo scanning settings stay as they are on the
  phone.
- The JSON-LD export includes the honey bee records: hives and apiaries as places, mite checks as SOSA observations
  of the hive, and inspections, treatments, feeding, harvests and colony events as schema.org events about it.
- The honey bee guide, in the honey bee section: what every beekeeper must do, setting up a hive, working a hive,
  the beekeeping year, swarms, feeding bees, taking honey, checking for Varroa mite, brood diseases, small hive beetle
  and wax moth, exotic mites to report and, for gardens in Queensland, keeping bees there. Each page says when its
  facts were last checked and links the pages they come from: the Code of Practice, BeeAware, Business Queensland,
  Agriculture Victoria, Plant Health Australia, the Professional Beekeepers pages on Extension AUS and the Food
  Standards Code.
- Six more native bees in the animal knowledge base, from the Australian Museum: the peacock carpenter bee, the
  feathery Leioproctus bee, and the leafcutter, masked, Nomia and furrow bees. They count among the native bees seen
  in the yard.
