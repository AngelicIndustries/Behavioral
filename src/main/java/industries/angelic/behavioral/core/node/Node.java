package industries.angelic.behavioral.core.node;

/**
 * An immutable behaviour definition, shared by every agent that uses it. Each agent gets its own {@link Task} tree
 * from {@link #instantiate()}.
 */
public abstract class Node<H> {

    private final String name;

    protected Node(String name) {
        if (name == null || name.isEmpty() || name.indexOf('/') >= 0) {
            throw new IllegalArgumentException("Node names must be non-empty and free of '/': " + name);
        }
        this.name = name;
    }

    public final String name() {
        return name;
    }

    /** Builds the task tree for one agent, with this node at the root. */
    public final Task<H> instantiate() {
        return instantiate("");
    }

    public final Task<H> instantiate(String parentPath) {
        String path = parentPath.isEmpty() ? name : parentPath + "/" + name;
        Task<H> task = createTask(path);
        if (task == null || !task.path()
            .equals(path)) {
            throw new IllegalStateException("Node " + name + " must create its task at " + path);
        }
        return task;
    }

    protected abstract Task<H> createTask(String path);

    @Override
    public String toString() {
        return name;
    }
}
