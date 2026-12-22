package industries.angelic.behavioral.compat;

import ganymedes01.etfuturum.entities.EntityNewBoat;
import ganymedes01.etfuturum.entities.EntityNewBoatSeat;
import industries.angelic.behavioral.entity.BoatRegistry;

public final class EtFuturumBoats {

    private EtFuturumBoats() {}

    public static void register() {
        BoatRegistry.register(EntityNewBoat.class, EntityNewBoat::getControllingPassenger);
        BoatRegistry.registerSeat(EntityNewBoatSeat.class, EntityNewBoatSeat::getBoat);
    }
}
