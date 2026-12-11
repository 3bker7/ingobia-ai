package ai.ingobia.voice;

import java.util.List;

/**
 * The seam above the resolver. Today one spoken command becomes exactly one Action, so the only
 * implementation is one action per sentence; a plan of several actions can arrive later behind this
 * same name without the executor knowing the difference. Nothing here runs anything.
 */
public interface Planner {

    /** What the owner's words ask for, in order. Empty when the words ask for nothing it knows. */
    List<Action> plan(String text);
}
