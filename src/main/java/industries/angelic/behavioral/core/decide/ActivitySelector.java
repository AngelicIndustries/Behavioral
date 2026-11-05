package industries.angelic.behavioral.core.decide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;

/**
 * Chooses which {@link Activity} runs, with commitment built in (FRAMEWORK_BRIEF R4, R5):
 * <ul>
 * <li>Activities scoring zero aren't options. Among the rest, the highest rank wins, and a higher-rank option
 * pre-empts the running activity at once.</li>
 * <li>A same-rank challenger is only considered after the running activity's minimum time, or when one of its
 * interrupts fires, and must beat the running score plus its inertia.</li>
 * <li>A running activity's score fades as it loses interest; at zero it is dropped and must wait before retrying.
 * Failing has the same wait; finishing has the activity's cooldown.</li>
 * <li>An activity pre-empted by a higher rank, or halted with the selector, is resumed afterwards if it is still an
 * option.</li>
 * <li>Fresh choices within a rank are weighted by score, or simply the best.</li>
 * </ul>
 * Each activity's tree runs at {@code <selector>/<activity>}. Requests made by a tree in the tick it finishes are
 * discarded, and the next activity starts in the same tick.
 */
public final class ActivitySelector<H> extends Node<H> {

    public enum Choice {
        /** Pick at random, weighted by score. Gives variety among similar options. */
        WEIGHTED,
        /** Pick the highest score; ties go to the first listed. */
        BEST
    }

    private static final int DEFAULT_RESUME_WINDOW = 200;

    private final List<Activity<H>> activities;
    private final Choice choice;
    private final int resumeWindow;

    private ActivitySelector(String name, List<Activity<H>> activities, Choice choice, int resumeWindow) {
        super(name);
        if (activities.isEmpty()) {
            throw new IllegalArgumentException(name + " needs at least one activity");
        }
        Set<String> names = new HashSet<>();
        for (Activity<H> activity : activities) {
            if (!names.add(activity.name())) {
                throw new IllegalArgumentException("Two activities of " + name + " are both named " + activity.name());
            }
        }
        this.activities = Collections.unmodifiableList(new ArrayList<>(activities));
        this.choice = choice;
        this.resumeWindow = resumeWindow;
    }

    @SafeVarargs
    public static <H> ActivitySelector<H> of(String name, Activity<H>... activities) {
        return new ActivitySelector<>(name, Arrays.asList(activities), Choice.WEIGHTED, DEFAULT_RESUME_WINDOW);
    }

    public ActivitySelector<H> choosing(Choice choice) {
        return new ActivitySelector<>(name(), activities, choice, resumeWindow);
    }

    /** How long an interrupted activity is remembered for resuming. Default 200 ticks. */
    public ActivitySelector<H> resumeWithin(int ticks) {
        return new ActivitySelector<>(name(), activities, choice, ticks);
    }

    public List<Activity<H>> activities() {
        return activities;
    }

    @Override
    protected Task<H> createTask(String path) {
        return new SelectorTask(path);
    }

    private final class SelectorTask extends Task<H> {

        private final List<Task<H>> bodies = new ArrayList<>();
        private final long[] readyAt = new long[activities.size()];
        private final float[] scores = new float[activities.size()];
        private int current = -1;
        private long startedAt;
        private int resume = -1;
        private long resumeUntil;
        private boolean resumed;

        SelectorTask(String path) {
            super(path);
            for (Activity<H> activity : activities) {
                bodies.add(
                    activity.body()
                        .instantiate(path + "/" + activity.name()));
            }
        }

        @Override
        public List<Task<H>> children() {
            return Collections.unmodifiableList(bodies);
        }

        @Override
        protected Status onTick(Agent<H> agent) {
            long now = agent.currentTick();
            boolean explain = agent.trace()
                .enabled();
            score(agent, now);
            String reason = decide(agent, now, explain);
            Status status = Status.FAILURE;
            if (current >= 0) {
                int ran = current;
                status = tickCurrent(agent);
                if (status != Status.RUNNING) {
                    finish(ran, status, now);
                    int next = choose(agent, now, ran);
                    if (explain) {
                        reason = name(ran) + (status == Status.SUCCESS ? " finished" : " failed")
                            + (next >= 0 ? ", " + started(next) : "");
                    }
                    if (next >= 0) {
                        switchTo(agent, next, now);
                        int second = current;
                        Status nextStatus = tickCurrent(agent);
                        if (nextStatus != Status.RUNNING) {
                            finish(second, nextStatus, now);
                        } else {
                            status = Status.RUNNING;
                        }
                    }
                }
            }
            if (explain) {
                agent.trace()
                    .decision(path(), reason + " | " + scoreList());
            }
            return status;
        }

        @Override
        protected void onHalt(Agent<H> agent) {
            resume = -1;
            if (current >= 0) {
                bodies.get(current)
                    .halt(agent);
                // A parent or a reflex interrupted us; pick the same activity up again when we run next.
                if (activities.get(current)
                    .isResumable()) {
                    resume = current;
                    resumeUntil = agent.currentTick() + resumeWindow;
                }
            }
            current = -1;
        }

        private void score(Agent<H> agent, long now) {
            for (int i = 0; i < scores.length; i++) {
                if (now < readyAt[i]) {
                    scores[i] = 0f;
                    continue;
                }
                Activity<H> activity = activities.get(i);
                float score = activity.score()
                    .score(agent);
                if (Float.isNaN(score)) {
                    throw new IllegalStateException("Activity " + activity + " scored NaN");
                }
                score = Math.max(0f, Math.min(1f, score));
                if (i == current) {
                    score *= activity.interest(now - startedAt);
                }
                scores[i] = score;
            }
        }

        /** Applies the switching rules; returns the reason when {@code explain} is set. */
        private String decide(Agent<H> agent, long now, boolean explain) {
            if (current < 0) {
                int next = choose(agent, now, -1);
                if (next < 0) {
                    return explain ? "nothing to do" : null;
                }
                switchTo(agent, next, now);
                return explain ? started(next) : null;
            }
            Activity<H> running = activities.get(current);
            if (scores[current] <= 0f) {
                boolean bored = running.interest(now - startedAt) <= 0f;
                if (bored) {
                    readyAt[current] = now + running.retryAfter();
                }
                String why = explain ? name(current) + (bored ? " lost interest" : " no longer applies") : null;
                int next = choose(agent, now, current);
                switchTo(agent, next, now);
                return explain && next >= 0 ? why + ", " + started(next) : why;
            }
            if (topRank() > running.rank()) {
                int next = choose(agent, now, current);
                String why = explain ? name(next) + " outranks " + name(current) : null;
                if (running.isResumable()) {
                    resume = current;
                    resumeUntil = now + resumeWindow;
                }
                switchTo(agent, next, now);
                return why;
            }
            String interrupt = firedInterrupt(agent, running);
            long ran = now - startedAt;
            if (interrupt == null && ran < running.minTicks()) {
                return explain ? "keep " + name(current) + " (" + ran + "/" + running.minTicks() + " ticks)" : null;
            }
            int challenger = bestOther(running.rank());
            float bar = scores[current] + running.inertia();
            if (challenger >= 0 && scores[challenger] > bar) {
                // Beaten while fading counts as giving up: without the wait it would win straight back at full
                // interest next tick.
                if (running.interest(ran) < 1f) {
                    readyAt[current] = now + running.retryAfter();
                }
                String why = explain ? String.format(
                    Locale.ROOT,
                    "%s %.2f beats %s %.2f+%.2f%s",
                    name(challenger),
                    scores[challenger],
                    name(current),
                    scores[current],
                    running.inertia(),
                    interrupt == null ? "" : " after " + interrupt) : null;
                switchTo(agent, challenger, now);
                return why;
            }
            return explain ? "keep " + name(current) + (interrupt == null ? "" : " despite " + interrupt) : null;
        }

        /** Picks a fresh activity from the top rank, skipping {@code exclude}; -1 when nothing is an option. */
        private int choose(Agent<H> agent, long now, int exclude) {
            resumed = false;
            int top = Integer.MIN_VALUE;
            for (int i = 0; i < scores.length; i++) {
                if (i != exclude && scores[i] > 0f) {
                    top = Math.max(
                        top,
                        activities.get(i)
                            .rank());
                }
            }
            if (top == Integer.MIN_VALUE) {
                return -1;
            }
            if (resume >= 0) {
                boolean expired = now >= resumeUntil;
                boolean valid = !expired && resume != exclude
                    && scores[resume] > 0f
                    && activities.get(resume)
                        .rank() == top;
                if (valid) {
                    int index = resume;
                    resume = -1;
                    resumed = true;
                    return index;
                }
                if (expired) {
                    resume = -1;
                }
            }
            int best = -1;
            float total = 0f;
            for (int i = 0; i < scores.length; i++) {
                if (i == exclude || scores[i] <= 0f
                    || activities.get(i)
                        .rank() != top) {
                    continue;
                }
                if (best < 0 || scores[i] > scores[best]) {
                    best = i;
                }
                total += scores[i];
            }
            if (choice == Choice.BEST) {
                return best;
            }
            float roll = agent.random()
                .nextFloat() * total;
            int picked = best;
            for (int i = 0; i < scores.length; i++) {
                if (i == exclude || scores[i] <= 0f
                    || activities.get(i)
                        .rank() != top) {
                    continue;
                }
                picked = i;
                roll -= scores[i];
                if (roll < 0f) {
                    break;
                }
            }
            return picked;
        }

        private int topRank() {
            int top = Integer.MIN_VALUE;
            for (int i = 0; i < scores.length; i++) {
                if (scores[i] > 0f) {
                    top = Math.max(
                        top,
                        activities.get(i)
                            .rank());
                }
            }
            return top;
        }

        private int bestOther(int rank) {
            int best = -1;
            for (int i = 0; i < scores.length; i++) {
                if (i == current || scores[i] <= 0f
                    || activities.get(i)
                        .rank() != rank) {
                    continue;
                }
                if (best < 0 || scores[i] > scores[best]) {
                    best = i;
                }
            }
            return best;
        }

        private String firedInterrupt(Agent<H> agent, Activity<H> running) {
            for (Activity.Interrupt<H> interrupt : running.interrupts()) {
                if (interrupt.fired(agent)) {
                    return interrupt.name();
                }
            }
            return null;
        }

        private void switchTo(Agent<H> agent, int next, long now) {
            if (current >= 0) {
                bodies.get(current)
                    .halt(agent);
            }
            current = next;
            startedAt = now;
        }

        private Status tickCurrent(Agent<H> agent) {
            int mark = agent.actuation()
                .mark();
            Status status = bodies.get(current)
                .tick(agent);
            if (status != Status.RUNNING) {
                agent.actuation()
                    .rollback(mark, name(current) + (status == Status.SUCCESS ? " finished" : " failed"));
            }
            return status;
        }

        private void finish(int index, Status status, long now) {
            Activity<H> activity = activities.get(index);
            if (status == Status.FAILURE) {
                readyAt[index] = now + activity.retryAfter();
            } else if (activity.cooldown() > 0) {
                readyAt[index] = now + activity.cooldown();
            }
            if (current == index) {
                current = -1;
            }
        }

        /** "start x" or "resume x", for the choice {@link #choose} just made. */
        private String started(int index) {
            return (resumed ? "resume " : "start ") + name(index);
        }

        private String name(int index) {
            return activities.get(index)
                .name();
        }

        private String scoreList() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < scores.length; i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(name(i))
                    .append(' ')
                    .append(scores[i] == 0f ? "0" : String.format(Locale.ROOT, "%.2f", scores[i]));
                if (i == current) {
                    sb.append('*');
                }
            }
            return sb.toString();
        }
    }
}
