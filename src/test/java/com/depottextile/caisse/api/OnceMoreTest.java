package com.depottextile.caisse.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class OnceMoreTest {

    private final List<String> calls = new ArrayList<>();

    @Test
    void anAnswerIsGivenBackWithoutASecondCall() {
        assertThat(OnceMore.ifLost(() -> call("answer"))).isEqualTo("answer");
        assertThat(calls).hasSize(1);
    }

    @Test
    void aCallThatGotNoAnswerIsMadeOnceMore() {
        assertThat(OnceMore.ifLost(() -> lostThen("answer"))).isEqualTo("answer");
        assertThat(calls).hasSize(2);
    }

    @Test
    void aRefusalIsNotTriedAgain() {
        assertThatThrownBy(() -> OnceMore.ifLost(() -> {
            calls.add("call");
            throw new ApiException(409, "Refus.");
        })).isInstanceOf(ApiException.class).hasMessage("Refus.");
        assertThat(calls).hasSize(1);
    }

    @Test
    void aCallLostTwiceGivesUp() {
        assertThatThrownBy(() -> OnceMore.ifLost(() -> {
            calls.add("call");
            throw new ApiException("Perdu.");
        })).isInstanceOf(ApiException.class).hasMessage("Perdu.");
        assertThat(calls).hasSize(2);
    }

    private String call(String answer) {
        calls.add("call");
        return answer;
    }

    private String lostThen(String answer) {
        calls.add("call");
        if (calls.size() == 1) {
            throw new ApiException("Perdu.");
        }
        return answer;
    }
}
