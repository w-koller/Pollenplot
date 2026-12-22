# Copy for the Water tab: watering lines, each line's and each hand-watered zone's plan, the weather it is worked out
# from, and the line editor.
STRINGS = {
    "water_et0": "Today's reference evapotranspiration (ET₀) is %1$s mm.",
    "water_rain_week": "%1$s mm of rain counted in the last week.",
    "water_weather_credit": "Weather data by Open-Meteo.com.",
    "water_weather_updated": "The weather was last updated at %1$s.",
    "water_update": "Update the weather",
    "water_updating": "Updating the weather.",
    "water_updated_notice": "The weather is up to date.",
    "water_update_failed": "The weather could not be updated. Please check your internet connection and try again.",
    "water_no_place": "Please set your garden's location in Settings › Garden location to get a watering plan.",
    "water_no_weather": "There is no weather yet. Pollenplot will fetch it when the phone is online.",
    "water_lines": "Watering lines",
    "water_add_line": "Add a watering line",
    "line_name_needed": "Please give the line a name.",
    "line_zones_needed": "Please choose at least one zone this line waters.",
    "water_by_hand": "Watered by hand",
    "water_due": "Please water today between %1$s and %2$s, about %3$s L in all.",
    "water_wait": "Watering is due, but %1$s mm of rain is likely tomorrow, so it can wait a day.",
    "water_next": "The next watering is due on %1$s.",
    "water_not_this_week": "No watering is needed in the coming week.",
    "water_nothing": "None of the plants here has a recorded water need and size, so Pollenplot cannot work out a plan.",
    "water_no_weather_plan": "A plan needs the weather first.",
    "water_uncounted": "%1$s are not counted, because their water need or size is not recorded.",
    "water_used": "The plants have used %1$d%% of the water their roots can readily reach.",
    "water_per_plant": "%1$s, about %2$s L",
    "water_last": "Last watered on %1$s",
    "water_never": "No watering recorded yet",
    "water_watered": "I watered today",
    "water_watered_notice": "Recorded watering for %1$s today.",
    "water_how": "How the plan is worked out",
    "water_coming_up": "Coming up",
    "water_ahead_litres": "%1$s at %2$s, about %3$s L",
    "water_ahead_rain": "%1$s, but good rain is likely the day after",
    "water_day_today": "today",
    "water_day_tomorrow": "tomorrow",
    "water_day_on": "on %1$s",
    "water_next_litres": "Water %1$s at %2$s, about %3$s L.",
    "water_next_rain": "Watering is due %1$s, but good rain is likely the day after.",
    "water_tile_today": "Today, %1$s",
    "water_tile_tomorrow": "Tomorrow, %1$s",
    "water_tile_day": "%1$s, %2$s",
    "water_window": "Watering times",
    "water_window_body": "Pollenplot plans watering between %1$s and %2$s. Some water authorities set the hours a "
    "garden may be watered, so please choose hours that suit yours.",
    "water_window_from": "Start at %1$s",
    "water_window_to": "Finish by %1$s",
    "water_window_pick_from": "Watering starts at",
    "water_window_pick_to": "Watering finishes by",
    "water_window_set": "Set the time",
    "zone_watering": "Watering",
    "zone_on_line": "%1$s waters this zone.",
    "zone_by_hand": "This zone is watered by hand.",
    "zone_no_watering": "No watering is planned for this zone in the coming week.",
    "zone_open_water": "See the watering plan",

    "water_reminders": "Remind me when watering is due",
    "water_reminders_body": "Pollenplot looks at the weather each morning and sends a notification when a line or a "
    "zone is due for watering.",
    "water_reminders_off": "Notifications are off, so Pollenplot cannot remind you when watering is due. Please allow "
    "them to get reminders.",
    "notify_water_channel": "Watering",
    "notify_water_channel_description": "Reminders on the mornings a watering line or a zone is due for watering.",
    "notify_water_title_one": "%1$s is due for watering",
    "notify_water_litres": "%1$s, about %2$s L in all",
    "notify_water_window": "Please water between %1$s and %2$s.",
    "notify_water_pots": "%1$s, deeply, before tomorrow's heat",
    "water_pots_heat": "Tomorrow is forecast to reach %1$s °C. Please water the pots in %2$s deeply this morning, until "
    "water runs out of the bottom of each pot.",

    "water_new_line": "New watering line",
    "water_line": "Watering line",
    "water_edit_line": "Edit line",
    "water_method": "How it waters",
    "water_method_drip_line": "Drip line",
    "water_method_drippers": "Drippers",
    "water_method_sprays": "Micro-sprays",
    "water_method_sprinkler": "Sprinkler",
    "water_method_hose": "Hose",
    "water_method_can": "Watering can",
    "water_zones": "Zones it waters",
    "water_flow": "Flow of the whole line in litres an hour",
    "water_flow_hint": "Please add up the drippers' rates, such as 10 drippers at 4 L an hour for 40 L an hour.",
    "water_pooling": "Minutes before water pools",
    "water_pooling_hint": "Please run the line and time how long it takes for water to start pooling. Pollenplot then "
    "splits longer runs into shorter ones with a break between them.",
    "water_runoff": "This line puts on about %1$s mm an hour. FAO puts how fast %2$s soaks water in at %3$s to %4$s mm an hour, so water may pool and run off.",
    "water_runoff_time_it": "To split each run so the water soaks in, please time how long the line runs before water "
    "starts to pool, and add that to the line.",
    "water_runoff_whole": "Water takes longer to pool than the line runs, so there is no need to split its runs.",
    "water_delete_title": "Delete this line?",
    "water_delete_body": "This removes the line and the waterings recorded for it.",
    "water_settings": "Watering settings",
}

PLURALS = {
    "notify_water_title": {"one": "%d watering is due today", "other": "%d waterings are due today"},
    "notify_water_minutes": {"one": "%1$s, for %2$d minute", "other": "%1$s, for %2$d minutes"},
    "water_due_minutes": {
        "one": "Please water today between %1$s and %2$s, for %3$d minute, which puts on about %4$s L.",
        "other": "Please water today between %1$s and %2$s, for %3$d minutes, which puts on about %4$s L.",
    },
    "water_next_minutes": {"one": "Water %1$s at %2$s, for %3$d minute.", "other": "Water %1$s at %2$s, for %3$d minutes."},
    "water_ahead_minutes": {"one": "%1$s at %2$s, for %3$d minute", "other": "%1$s at %2$s, for %3$d minutes"},
    "water_cycles_even": {
        "one": "Please run it as %1$d run of %2$d minutes, with 30 minutes to an hour between runs, so the water soaks in.",
        "other": "Please run it as %1$d runs of %2$d minutes, with 30 minutes to an hour between them, so the water "
        "soaks in.",
    },
    "water_cycles_uneven": {
        "one": "Please run it as %1$d run of %2$d to %3$d minutes, with 30 minutes to an hour between runs, so the water "
        "soaks in.",
        "other": "Please run it as %1$d runs of %2$d to %3$d minutes, with 30 minutes to an hour between them, so the "
        "water soaks in.",
    },
    "water_pairing": {
        "one": "%1$s needs much less water than %2$s. With drippers of the same size it would get about %3$d time what "
        "it needs, so please give it a smaller dripper or cap its dripper.",
        "other": "%1$s needs much less water than %2$s. With drippers of the same size it would get about %3$d times "
        "what it needs, so please give it a smaller dripper or cap its dripper.",
    },
}
