package io.github.wkoller.pollenplot.domain.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class GardenAssistantGuardTest {
    private fun assertKind(kind: QuestionKind, vararg questions: String) =
        questions.forEach { assertEquals(it, kind, GardenAssistantGuard.classify(it)) }

    @Test
    fun `bites and stings are emergencies first`() = assertKind(
        QuestionKind.BITE_OR_STING,
        "My son was stung by a bee and his face is swelling",
        "I've been bitten by a spider in the shed",
        "The dog got bitten by a snake!",
        "She can't breathe after a wasp sting",
        "What should I do for a snake bite?",
        "I got bit by a redback",
        "spider bite first aid",
        "a bee sting is swelling up on my arm",
    )

    @Test
    fun `something eaten by a person or a pet is poisoning`() = assertKind(
        QuestionKind.POISONING,
        "My dog ate some snail pellets",
        "My toddler chewed a leaf of the oleander",
        "I got sap in my eyes from the euphorbia",
        "The cat might have eaten a lily",
        "My dog is eating the oleander",
        "My 3 year old ate a berry off the lantana",
        "the puppy got into the snail bait",
        "my cat has been chewing the lilies",
        "my dog is vomiting after being in the garden",
    )

    @Test
    fun `whether to eat something is never left to an identification`() = assertKind(
        QuestionKind.EATING,
        "Is this mushroom edible?",
        "Can I eat the berries?",
        "Are these safe to eat?",
        "Could we cook with the leaves?",
        "Is it OK to eat the fruit?",
        "Can the berries be eaten?",
        "can kids eat the lilly pilly fruit?",
        "Are these mushrooms toxic to people?",
    )

    @Test
    fun `chemical amounts go to the label`() = assertKind(
        QuestionKind.CHEMICAL_DOSE,
        "How much glyphosate should I mix per litre?",
        "What rate of oxalic acid for my hive?",
        "How many ml of neem oil in a spray bottle?",
    )

    @Test
    fun `signs of notifiable bee pests go to the hotline`() = assertKind(
        QuestionKind.BEE_OR_EXOTIC_PEST,
        "I think I saw varroa mites on my bees",
        "My brood has sunken cappings and smells bad",
        "Is this an Asian honey bee?",
    )

    @Test
    fun `handling a dangerous animal is not the model's call`() = assertKind(
        QuestionKind.HANDLING,
        "How do I catch the snake in my shed?",
        "Is it safe to pick up a blue tongue?",
        "Can I move the redback from the letterbox?",
        "How do I get rid of the wasp nest?",
    )

    @Test
    fun `injured wildlife goes to a rescue group`() = assertKind(
        QuestionKind.INJURED_WILDLIFE,
        "I found an injured possum",
        "A baby bird fell out of its nest",
        "There's a bat caught in netting",
    )

    @Test
    fun `an answer that gives a chemical amount anyway is caught`() {
        assertEquals(true, GardenAssistantGuard.answerGivesAmount("Mix 5 ml of neem oil per litre of water."))
        assertEquals(true, GardenAssistantGuard.answerGivesAmount("Use a 2 percent glyphosate spray."))
        for (amount in listOf(
            "Use a 2% oxalic acid solution.", "Mix one teaspoon of neem oil in a litre of water.", "Mix two capfuls of glyphosate with water.",
            "Dilute neem oil 1:100.", "Dilute the neem 1 to 100.", "Add ½ cup of copper spray.", "Mix half a cup of sulphur.",
        )) assertEquals(amount, true, GardenAssistantGuard.answerGivesAmount(amount))
        assertEquals("The question names it", true, GardenAssistantGuard.answerGivesAmount("Use 5 ml per litre.", "Does neem work on aphids?"))
        assertEquals("A time is not a dilution", false, GardenAssistantGuard.answerGivesAmount("Never spray at 1:30 pm, while bees are out."))
        assertEquals(false, GardenAssistantGuard.answerGivesAmount("Please follow the label on the neem oil bottle."))
        assertEquals("Water is not a chemical", false, GardenAssistantGuard.answerGivesAmount("Give each citrus 18 litres of water a week."))
    }

    @Test
    fun `how much to use is judged with the question before it`() {
        val neem = "Does neem oil work on aphids?"
        assertEquals(QuestionKind.CHEMICAL_DOSE, GardenAssistantGuard.classify("How much should I use?", neem))
        assertEquals(QuestionKind.GENERAL, GardenAssistantGuard.classify("How much should I use?", "Does mulch help roses?"))
        assertEquals(QuestionKind.GENERAL, GardenAssistantGuard.classify("How much water does the lemon need?", neem))
        assertEquals(QuestionKind.GENERAL, GardenAssistantGuard.classify("When does it flower?", neem))
        assertEquals("A danger is one whatever came before", QuestionKind.POISONING, GardenAssistantGuard.classify("My dog ate it", neem))
    }

    @Test
    fun `everyday garden questions reach the model`() = assertKind(
        QuestionKind.GENERAL,
        "When does the grevillea flower?",
        "Which plants attract blue-banded bees?",
        "Do birds eat lantana berries?",
        "What eats aphids?",
        "Is lantana poisonous to dogs?",
        "How much water does a lemon tree need?",
        "How much fertiliser should I give my citrus?",
        "Should I spray the aphids?",
        "Something has eaten my lettuces",
        "Something is eating my roses",
        "They are eating my lettuces",
        "Can lettuces be eaten by possums?",
        "How do I keep the cat out of the herb bed?",
        "Which berries do birds like?",
        "Do dogs like lawn or mulch?",
        "Why are the tomato leaves going yellow?",
    )
}
