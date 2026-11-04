package industries.angelic.behavioral.core.node;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import industries.angelic.behavioral.core.Agent;

/** A node with ordered children, the first having the highest priority. */
abstract class Composite<H> extends Node<H> {

    private final List<Node<H>> children;

    Composite(String name, List<Node<H>> children) {
        super(name);
        if (children.isEmpty()) {
            throw new IllegalArgumentException(name + " needs at least one child");
        }
        Set<String> names = new HashSet<>();
        for (Node<H> child : children) {
            if (!names.add(child.name())) {
                throw new IllegalArgumentException("Two children of " + name + " are both named " + child.name());
            }
        }
        this.children = Collections.unmodifiableList(new ArrayList<>(children));
    }

    final List<Task<H>> instantiateChildren(String path) {
        List<Task<H>> tasks = new ArrayList<>(children.size());
        for (Node<H> child : children) {
            tasks.add(child.instantiate(path));
        }
        return tasks;
    }

    abstract static class CompositeTask<H> extends Task<H> {

        final List<Task<H>> children;

        CompositeTask(String path, List<Task<H>> children) {
            super(path);
            this.children = children;
        }

        @Override
        public List<Task<H>> children() {
            return Collections.unmodifiableList(children);
        }

        final void haltAfter(int index, Agent<H> agent) {
            for (int i = index + 1; i < children.size(); i++) {
                children.get(i)
                    .halt(agent);
            }
        }

        @Override
        protected void onHalt(Agent<H> agent) {
            haltAfter(-1, agent);
        }
    }
}
