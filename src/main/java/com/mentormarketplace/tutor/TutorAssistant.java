package com.mentormarketplace.tutor;

import java.util.List;

public interface TutorAssistant {

    /**
     * @param history earlier turns, oldest first
     * @throws TutorUnavailableException when no answer could be produced
     */
    String answer(List<TutorTurn> history, String question);
}
