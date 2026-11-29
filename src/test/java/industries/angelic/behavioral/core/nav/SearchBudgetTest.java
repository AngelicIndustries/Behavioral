package industries.angelic.behavioral.core.nav;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SearchBudgetTest {

    /**
     * Runs searches that each ask for {@code asked} nodes every tick, from tick {@code from} to before {@code to},
     * and returns how long any waited.
     */
    private static int crowd(SearchBudget budget, int[] waited, int asked, long from, long to) {
        int searches = waited.length;
        int worst = 0;
        for (long tick = from; tick < to; tick++) {
            for (int i = 0; i < searches; i++) {
                int granted = budget.grant(tick, asked, waited[i]);
                waited[i] = granted == 0 ? waited[i] + 1 : 0;
                worst = Math.max(worst, waited[i]);
            }
        }
        return worst;
    }

    @Test
    public void grantsUntilTheAllowanceIsSpent() {
        SearchBudget budget = new SearchBudget(1000);
        assertEquals(500, budget.grant(1, 500, 0));
        assertEquals(500, budget.grant(1, 500, 0));
        assertEquals(0, budget.grant(1, 500, 0));
        assertEquals(1, budget.deferred());
    }

    @Test
    public void unusedNodesGoBack() {
        SearchBudget budget = new SearchBudget(1000);
        assertEquals(800, budget.grant(1, 800, 0));
        budget.giveBack(1, 700);
        assertEquals(500, budget.grant(1, 500, 0));
        assertEquals(400, budget.grant(1, 500, 0));
    }

    @Test
    public void theAllowanceIsSplitAmongTheSearches() {
        SearchBudget budget = new SearchBudget(1000);
        for (int i = 0; i < 4; i++) {
            budget.grant(1, 500, 0);
        }
        // Four searches asked on tick 1, so each gets a quarter on tick 2.
        for (int i = 0; i < 4; i++) {
            assertEquals(250, budget.grant(2, 500, 0));
        }
        assertEquals(0, budget.grant(2, 500, 0));
    }

    @Test
    public void theLongestWaitingGoFirst() {
        SearchBudget budget = new SearchBudget(2 * SearchBudget.MIN_SHARE);
        // Tick 1: the first takes everything, the other two wait.
        assertEquals(32, budget.grant(1, 100, 0));
        assertEquals(0, budget.grant(1, 100, 0));
        assertEquals(0, budget.grant(1, 100, 0));
        // Tick 2: only two minimal shares fit, and the two that waited get them, though they ask last.
        assertEquals(0, budget.grant(2, 100, 0));
        assertEquals(16, budget.grant(2, 100, 1));
        assertEquals(16, budget.grant(2, 100, 1));
    }

    @Test
    public void chargedSearchesTakeFromTheSlicedOnes() {
        SearchBudget budget = new SearchBudget(1000);
        budget.charge(1, 1500);
        assertEquals(0, budget.grant(1, 500, 0));
        // 500 of debt carries into tick 2.
        assertEquals(500, budget.grant(2, 1000, 1));
        assertEquals(0, budget.grant(2, 1000, 0));
    }

    @Test
    public void debtIsCappedAndForgottenAfterAGap() {
        SearchBudget budget = new SearchBudget(100);
        budget.charge(1, 100000);
        assertEquals(0, budget.grant(2, 50, 0));
        assertEquals(50, budget.grant(3, 50, 1));
        budget.charge(3, 100000);
        assertEquals(50, budget.grant(20, 50, 0));
    }

    @Test
    public void everySearchMovesEachTickWhenSharesGoRound() {
        // Twenty searches each wanting 500 nodes a tick, against an allowance of 1000: 50 each.
        SearchBudget budget = new SearchBudget(1000);
        int[] waited = new int[20];
        crowd(budget, waited, 500, 1, 3);
        budget.resetStats();
        assertEquals(0, crowd(budget, waited, 500, 3, 200));
        assertEquals(1000, budget.peak());
    }

    @Test
    public void aBigCrowdTakesTurns() {
        // Sixty searches, room for twenty minimal shares a tick: each goes every third tick.
        SearchBudget budget = new SearchBudget(20 * SearchBudget.MIN_SHARE);
        int[] waited = new int[60];
        crowd(budget, waited, 500, 1, 6);
        budget.resetStats();
        int worst = crowd(budget, waited, 500, 6, 300);
        assertTrue("waited " + worst, worst <= 2);
        assertEquals(20 * SearchBudget.MIN_SHARE, budget.peak());
    }

    @Test
    public void unlimitedGrantsEverything() {
        SearchBudget budget = new SearchBudget(0);
        for (int i = 0; i < 100; i++) {
            assertEquals(500, budget.grant(1, 500, 0));
        }
        budget.grant(2, 1, 0);
        assertEquals(50000, budget.peak());
    }
}
