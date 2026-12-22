# Copy for "Add from photos": photos of the garden shared with Claude or Gemini, the answers pasted back, the review
# against Pollenplot's own models, the import and what is left to finish.
STRINGS = {
    "seed_title": "Add from photos",
    "settings_seed": "Add from photos",
    "settings_seed_body": "Claude or Gemini can look at photos of your garden and tell Pollenplot what grows where.",
    "seed_receive_label": "Add to Pollenplot",

    # Setup
    "setup_welcome_step_start": "Your garden, from photos or zone by zone",
    "setup_start_title": "Your garden",
    "setup_start_body": "Pollenplot can start your garden from photos with Claude or Gemini, through your own account "
    "with them. You can also choose your first zones yourself, or skip this step and add them later.",
    "setup_start_photos": "Set up from photos",
    "setup_start_photos_body": "Claude or Gemini looks at up to ten photos at a time, and you check what it found "
    "before anything is added.",
    "setup_start_zones": "Choose zones myself",
    "setup_start_zones_body": "You tick the kinds of zone your garden has, and add its plants later.",

    # Starting
    "seed_intro_title": "Your garden from photos",
    "seed_intro_body": "Claude or Gemini can look at photos of your garden and say which zones, plants and other things "
    "it sees. Pollenplot then checks each plant with its own models and shows you everything before anything is added.",
    "seed_intro_steps": "How it works",
    "seed_intro_step_choose": "Please choose up to ten photos of your garden.",
    "seed_intro_step_send": "Send them to Claude or Gemini with the prompt Pollenplot writes.",
    "seed_intro_step_paste": "Copy the answer and paste it here.",
    "seed_intro_step_more": "Add more photos in further rounds until the whole garden is covered.",
    "seed_privacy_title": "Your photos",
    "seed_privacy": "Your photos go to Claude or Gemini under your own account, as numbered copies without their "
    "location. Pollenplot itself sends nothing anywhere, and your original photos stay on your phone.",
    "seed_choose": "Choose photos",
    "seed_paste_only": "Paste an answer",
    "seed_preparing": "Numbering the photos.",

    # Sending a round
    "seed_round_title": "Round %1$d",
    "seed_round_photos_range": "Photos %1$d to %2$d",
    "seed_round_photo_one": "Photo %1$d",
    "seed_send_title": "Send the photos",
    "seed_send_body": "Please send the photos and the prompt to Claude or Gemini. Pollenplot copies the prompt as well, "
    "so please paste it into the chat if it does not appear there.",
    "seed_send_claude": "Send to Claude",
    "seed_send_gemini": "Send to Gemini",
    "seed_send_other": "Send to another app",
    "seed_copy_prompt": "Copy the prompt",
    "seed_prompt_copied": "The prompt is copied.",
    "seed_prompt_label": "Prompt for round %1$d",
    "seed_send_none": "No app on this phone can take the photos. Please install Claude or Gemini, or copy the prompt "
    "and attach the photos yourself.",
    "seed_new_chat": "The chat for the earlier rounds already holds %1$d photos. Please start a new chat for this "
    "round, because long chats with many photos lose detail. The prompt lists what the earlier rounds found.",
    "seed_paste_title": "The assistant's answer",
    "seed_paste_body": "When the answer is ready, please copy all of it, come back to Pollenplot and press Paste the "
    "answer. You can also share the answer with Pollenplot from the assistant's app.",
    "seed_paste": "Paste the answer",
    "seed_paste_field": "The answer",
    "seed_paste_field_hint": "Please paste the whole answer here, with the pollenplot-seed block at its end.",
    "seed_paste_read": "Read the answer",
    "seed_paste_needed": "Please paste the answer first.",
    "seed_paste_empty": "The clipboard holds no text. Please copy the answer, or paste it into the box.",
    "seed_models_looking": "Pollenplot's models are looking at the photos, %1$d of %2$d done. You can send them "
    "meanwhile.",
    "seed_models_done": "Pollenplot's models have looked at every photo.",

    # An answer
    "seed_answer_added": "Added the answer to round %1$d.",
    "seed_failed_no_block": "This text holds no pollenplot-seed block. Please copy the whole answer, with the block at "
    "its end.",
    "seed_failed_cut_off": "The answer stops before its block ends. Please copy the whole answer, or ask the assistant "
    "to finish it.",
    "seed_failed_not_json": "The block in this answer could not be read. Please ask the assistant to write the block "
    "again in the form the prompt gives.",
    "seed_failed_newer": "This answer was written for a later version of Pollenplot. Please update Pollenplot, or send "
    "the prompt again.",
    "seed_failed_too_large": "This text is longer than an answer can be. Please copy the answer on its own.",
    "seed_failed_empty": "The block in this answer holds nothing to add. Please check that the assistant could see the "
    "photos.",
    "seed_full": "This session holds as many photos as it can. Please add what you have, then start again for the "
    "rest of the garden.",
    "seed_unreadable": "None of these photos could be read. Please choose others.",

    # Review
    "seed_review_title": "Review",
    "seed_rounds": "Rounds",
    "seed_round_answered": "Answer added",
    "seed_round_waiting": "Waiting for its answer",
    "seed_round_unreadable": "The answer could not be read",
    "seed_round_send": "Send",
    "seed_round_paste_again": "Paste again",
    "seed_round_remove": "Remove round",
    "seed_round_removed": "Removed round %1$d.",
    "seed_select_all": "Select all",
    "seed_select_none": "Clear all",
    "seed_add_more": "Add more photos",
    "seed_checking": "Checking the plants with Pollenplot's models, %1$d of %2$d done.",
    "seed_refresh": "Check again",
    "seed_no_pack": "The accurate pack checks each plant far better than the quick model on your phone. You can get it "
    "in Settings › Models.",
    "seed_get_pack": "Get the accurate pack",
    "seed_photos": "Photos",
    "seed_photo_number": "Photo %1$d",
    "seed_photo_waiting": "Photo %1$d, waiting for the models",
    "seed_zones": "Zones",
    "seed_zone_add": "Add this zone",
    "seed_zone_fill": "Fill in what this zone lacks",
    "seed_zone_in_garden": "Already in your garden",
    "seed_zone_name": "Name",
    "seed_zone_kind": "Kind",
    "seed_zone_sun": "Sun",
    "seed_zone_soil": "Soil",
    "seed_not_recorded": "Not recorded",
    "seed_zone_name_needed": "Please give the zone a name.",
    "seed_save": "Save",
    "seed_no_zone": "Plants without a zone",
    "seed_plant_in_pot": "In a pot",
    "seed_check_agrees": "The models agree",
    "seed_check_differs": "The models suggest another plant",
    "seed_check_unsure": "The models are not sure",
    "seed_check_not_checked": "Not checked",
    "seed_use_suggestion": "Use %1$s",
    "seed_assistant_unsure": "The assistant was unsure of this name.",
    "seed_name_not_known": "Not in Pollenplot's plant list",
    "seed_plant_change": "Change %1$s",
    "seed_edit_title": "Change the plant",
    "seed_edit_name": "Plant",
    "seed_edit_choose": "Choose the plant",
    "seed_edit_quantity": "How many",
    "seed_edit_quantity_needed": "Please give a number of 1 or more.",
    "seed_edit_zone": "Zone",
    "seed_edit_no_zone": "No zone",
    "seed_also_found": "Pollenplot also found",
    "seed_also_found_body": "Pollenplot's models found these in the photos, and the answers do not name them. Please "
    "tick the ones to add.",
    "seed_built": "Built in the yard",
    "seed_watering": "Watering",
    "seed_water": "Water for wildlife",
    "seed_hotels": "Bee hotels",
    "seed_hotel_name": "Bee hotel",
    "seed_animals": "Animals seen",
    "seed_in_zone": "In %1$s",
    "seed_notes": "The assistant's notes",
    "seed_notes_body": "These are the assistant's own words, as it wrote them. Pollenplot does not act on them.",
    "seed_empty": "The answers hold nothing to add yet.",
    "seed_import_none": "Please tick something to add.",
    "seed_discard": "Stop and discard",
    "seed_discard_title": "Stop adding from photos?",
    "seed_discard_body": "The answers and the numbered copies will be deleted. The photos stay in Pollenplot, and the "
    "plants its models found in them wait in the Review queue.",
    "seed_discard_confirm": "Stop",

    # Summary
    "seed_summary_title": "Added to your garden",
    "seed_summary_coming": "Coming up",
    "seed_summary_coming_body": "Pollenplot works out these jobs from its own rules for what was added.",
    "seed_summary_coming_none": "Nothing is due in the next four weeks for what was added.",
    "seed_summary_finish": "To finish",
    "seed_summary_finish_body": "Photos cannot show these, and Pollenplot needs them for its reminders.",
    "seed_follow_zone_sun": "Please say how much sun %1$s gets.",
    "seed_follow_zone_soil": "Please say what soil %1$s has.",
    "seed_follow_line_flow": "Please measure the flow of %1$s with a bucket test.",
    "seed_follow_pot_mix": "Please say when %1$s last had fresh potting mix.",
    "seed_follow_plant_name": "Please name %1$s, so Pollenplot can find its care.",
    "seed_summary_open": "Open",
    "seed_summary_done": "Done",
}

PLURALS = {
    "seed_some_unreadable": {"one": "%d photo could not be read and was left out.", "other": "%d photos could not be read and were left out."},
    "seed_answer_problems": {
        "one": "%d part of the answer could not be read and was left out.",
        "other": "%d parts of the answer could not be read and were left out.",
    },
    "seed_photos_waiting": {
        "one": "The models are still looking at %d photo. Please press Check again when they are done.",
        "other": "The models are still looking at %d photos. Please press Check again when they are done.",
    },
    "seed_left_unticked": {
        "one": "%d plant is in doubt and stays unticked. Please check its name before you add it.",
        "other": "%d plants are in doubt and stay unticked. Please check their names before you add them.",
    },
    "seed_plant_count": {"one": "%d plant", "other": "%d plants"},
    "seed_import_count": {"one": "Add %d record", "other": "Add %d records"},
    "seed_imported": {"one": "Added %d record to your garden.", "other": "Added %d records to your garden."},
    "seed_summary_zones": {"one": "%d zone", "other": "%d zones"},
    "seed_summary_plants": {"one": "%d kind of plant", "other": "%d kinds of plant"},
    "seed_summary_other": {"one": "%d other record", "other": "%d other records"},
}
