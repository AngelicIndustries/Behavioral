package industries.angelic.behavioral.gametest;

/** Thrown by a test's checks; the runner reports its message and moves on. */
public final class GameTestFailure extends RuntimeException {

    public GameTestFailure(String message) {
        super(message);
    }
}
