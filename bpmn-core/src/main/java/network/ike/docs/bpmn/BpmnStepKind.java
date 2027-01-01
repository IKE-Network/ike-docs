/*
 * Copyright © 2026 Knowledge Graphlet / IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package network.ike.docs.bpmn;

import java.util.Optional;

/**
 * The kinds of step in the first set, each with the words that write it in the text and the
 * element that writes it in BPMN XML. The words are working words.
 */
public enum BpmnStepKind {
    /** A task of no stated kind. */
    TASK("task", BpmnStepFamily.ACTIVITY, "task", false),
    /** A task a person does. */
    USER_TASK("user task", BpmnStepFamily.ACTIVITY, "userTask", false),
    /** A task that sends a message. */
    SEND_TASK("send task", BpmnStepFamily.ACTIVITY, "sendTask", false),
    /** A task that waits for a message. */
    RECEIVE_TASK("receive task", BpmnStepFamily.ACTIVITY, "receiveTask", false),
    /** A task that runs rules. */
    RULE_TASK("rule task", BpmnStepFamily.ACTIVITY, "businessRuleTask", false),
    /** A sub-process drawn closed. With a link to a process it is what BPMN calls a call activity. */
    SUBPROCESS("subprocess", BpmnStepFamily.ACTIVITY, "subProcess", false),
    /** A start event. */
    START("start", BpmnStepFamily.EVENT, "startEvent", false),
    /** A start event that a message starts. */
    MESSAGE_START("message start", BpmnStepFamily.EVENT, "startEvent", true),
    /** An intermediate event. */
    EVENT("event", BpmnStepFamily.EVENT, "intermediateThrowEvent", false),
    /** An intermediate event that waits for a message. */
    RECEIVE_EVENT("receive event", BpmnStepFamily.EVENT, "intermediateCatchEvent", true),
    /** An intermediate event that sends a message. */
    SEND_EVENT("send event", BpmnStepFamily.EVENT, "intermediateThrowEvent", true),
    /** An end event. */
    END("end", BpmnStepFamily.EVENT, "endEvent", false),
    /** An end event that sends a message. */
    MESSAGE_END("message end", BpmnStepFamily.EVENT, "endEvent", true),
    /** A gateway where one path is taken. */
    EXCLUSIVE("exclusive", BpmnStepFamily.GATEWAY, "exclusiveGateway", false),
    /** A gateway where every path is taken. */
    PARALLEL("parallel", BpmnStepFamily.GATEWAY, "parallelGateway", false);

    private final String words;
    private final BpmnStepFamily family;
    private final String element;
    private final boolean message;

    BpmnStepKind(String words, BpmnStepFamily family, String element, boolean message) {
        this.words = words;
        this.family = family;
        this.element = element;
        this.message = message;
    }

    /**
     * The words that write a step of this kind in the text.
     *
     * @return the words, one space between them
     */
    public String words() {
        return words;
    }

    /**
     * The family of the kind.
     *
     * @return activity, event or gateway
     */
    public BpmnStepFamily family() {
        return family;
    }

    /**
     * The element that writes a step of this kind in BPMN XML. A sub-process with a link to a
     * process is written as a {@code callActivity} instead.
     *
     * @return the element's local name
     */
    public String element() {
        return element;
    }

    /**
     * Whether the event has a message, which BPMN XML writes as a
     * {@code messageEventDefinition} inside the element.
     *
     * @return whether the kind is an event with a message
     */
    public boolean message() {
        return message;
    }

    /**
     * Whether a person does a step of this kind. Only such a step asks a request, and only at such
     * a step does a person choose the way that is taken.
     *
     * @return whether the kind is a user task
     */
    public boolean doneByPerson() {
        return this == USER_TASK;
    }

    /**
     * The kind that some words name.
     *
     * @param words the words, with one space between them
     * @return the kind, or empty when the words name none
     */
    public static Optional<BpmnStepKind> ofWords(String words) {
        for (BpmnStepKind kind : values()) {
            if (kind.words.equals(words)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }

    /**
     * The kind that an element of BPMN XML is.
     *
     * @param element the element's local name
     * @param message whether the element holds a {@code messageEventDefinition}
     * @return the kind, or empty when the first set has none for it
     */
    public static Optional<BpmnStepKind> ofElement(String element, boolean message) {
        for (BpmnStepKind kind : values()) {
            if (kind.element.equals(element) && kind.message == message) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
