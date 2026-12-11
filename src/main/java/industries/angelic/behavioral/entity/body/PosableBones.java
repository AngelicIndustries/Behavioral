package industries.angelic.behavioral.entity.body;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * A mob whose model's bones can be turned by hand, for showing a pose with the pose editor: each bone's turn is added
 * to the one its animation gives it, on the server, where its parts are checked against blocks, and on the client,
 * where it is drawn. Turns are radians about the bone's own x, y and z, as its model turns it.
 */
public interface PosableBones {

    /** Its model's bones, by name. */
    List<String> boneNames();

    /** Where each bone is in the world as drawn now, the middle of all of it and the bones under it. Client side. */
    Map<String, double[]> boneCenters(float partial);

    /** The turn added to a bone, or null for none. */
    float[] boneTurn(String bone);

    /** Adds a turn to a bone; null takes it off. */
    void setBoneTurn(String bone, float[] turn);

    /** Every bone's added turn, by name. */
    Map<String, float[]> boneTurns();

    /** More lines for a saved pose: where its mouth is, which of its parts are in blocks as posed. Server side. */
    default List<String> poseReport() {
        return Collections.emptyList();
    }
}
