package industries.angelic.behavioral.core.nav;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class EitherTest {

    @Test
    public void theSecondIsSizedToTheFirst() {
        Mobility amphibious = Either.of(Ground.walker(), Free.swimmer());
        assertEquals(1, amphibious.footprint());
        assertEquals(2, amphibious.height());
        Mobility big = Either.of(
            Ground.walker()
                .withCells(3, 4),
            Free.swimmer());
        assertEquals(3, big.footprint());
        assertEquals(4, big.height());
    }
}
