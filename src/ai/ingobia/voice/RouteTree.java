package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The shape of a recorded route: an action tree, not a list of steps.
 *
 * A list drifts. One step lands on the wrong screen and the rest of the list runs anyway, pressing things on a
 * screen nobody planned for. A tree says where the phone is: each action has children, and the phone has to match
 * one of them before it moves. The match has four outcomes - an intermediate action, the second-to-last, the last,
 * or nothing - and "nothing" abandons the whole route instead of stepping forward on a guess.
 *
 * This is the shape only. The plan format is still a line, and a branch is what this class is here for when the
 * walker records one.
 */
public final class RouteTree {

    /** No child matched: the route is over, and nothing after this runs. */
    public static final int NO_MATCH = 0;
    /** Matched an action that has actions after it. */
    public static final int MATCHED_MID = 1;
    /** Matched an action whose children are all last actions: one press from the end. */
    public static final int MATCHED_SECOND_LAST = 2;
    /** Matched the last action. */
    public static final int MATCHED_LAST = 3;

    public static final class Node {
        public final String action;
        public final List<Node> children = new ArrayList<Node>();

        public Node(String action) { this.action = action == null ? "" : action; }

        public Node add(Node child) {
            if (child != null) children.add(child);
            return this;
        }

        public boolean leaf() { return children.isEmpty(); }
    }

    /** One action after another, which is what a recorded line is. */
    public static Node chain(String[] actions) {
        if (actions == null || actions.length == 0) return null;
        Node root = new Node(actions[0]);
        Node at = root;
        for (int i = 1; i < actions.length; i++) {
            Node next = new Node(actions[i]);
            at.add(next);
            at = next;
        }
        return root;
    }

    /** Where a match sits in the tree. */
    public static int outcomeOf(Node matched) {
        if (matched == null) return NO_MATCH;
        if (matched.leaf()) return MATCHED_LAST;
        boolean allLast = true;
        for (int i = 0; i < matched.children.size(); i++) {
            if (!matched.children.get(i).leaf()) { allLast = false; break; }
        }
        return allLast ? MATCHED_SECOND_LAST : MATCHED_MID;
    }

    /**
     * A walk through the tree. Once a match fails the walk is abandoned for good: there is no method here that
     * resumes it, because resuming is how a list drifts.
     */
    public static final class Walk {
        private final Node root;
        private Node at;
        private boolean abandoned;
        private boolean finished;
        private int last = NO_MATCH;

        /** The walk starts before the first action: nothing is matched until the screen shows the root's action. */
        public Walk(Node root) { this.root = root; this.at = null; }

        public Node at() { return at; }

        public boolean abandoned() { return abandoned; }

        public boolean finished() { return finished; }

        public int last() { return last; }

        /** Matches the action the screen showed. Returns one of the four outcomes. */
        public int choose(String action) {
            if (abandoned || finished) return NO_MATCH;
            Node hit = null;
            if (at == null) {
                if (root != null && root.action.equals(action == null ? "" : action)) hit = root;
            } else {
                for (int i = 0; i < at.children.size(); i++) {
                    Node c = at.children.get(i);
                    if (c.action.equals(action == null ? "" : action)) { hit = c; break; }
                }
            }
            if (hit == null) {
                abandoned = true;
                last = NO_MATCH;
                return NO_MATCH;
            }
            at = hit;
            last = outcomeOf(hit);
            if (last == MATCHED_LAST) finished = true;
            return last;
        }

        /** Whether the next press may run: never after a failed match, never after the last action. */
        public boolean mayStep() { return !abandoned && !finished; }
    }
}
