package modcore.core;

import org.junit.jupiter.api.Test;
import zombie.iso.IsoObject;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldVisionAlphaTest {
    @Test
    void alreadyVisibleObjectDoesNotWriteAlphaAgain() {
        var object = new ObservedObject();
        int before = object.writes;

        CoreAPI.setFullVisionAlpha(object, 2);

        assertEquals(1.0f, object.getAlpha(2));
        assertEquals(before, object.writes);
    }

    @Test
    void restoresOnlyTheCurrentViewAndKeepsItsFadeTarget() {
        var object = new ObservedObject();
        object.setAlpha(0, 0.25f);
        object.setAlpha(2, 0.5f);
        object.setTargetAlpha(2, 0.25f);
        int before = object.writes;

        CoreAPI.setFullVisionAlpha(object, 2);
        CoreAPI.setFullVisionAlpha(object, 2);

        assertEquals(1.0f, object.getAlpha(2));
        assertEquals(0.25f, object.getAlpha(0));
        assertEquals(0.25f, object.getTargetAlpha(2));
        assertEquals(before + 1, object.writes);
    }

    @Test
    void restoresVisibilityAgainIfTheGameReducesItOnALaterFrame() {
        var object = new ObservedObject();
        object.setAlpha(2, 0.0f);
        CoreAPI.setFullVisionAlpha(object, 2);

        object.setAlpha(2, 0.5f);
        CoreAPI.setFullVisionAlpha(object, 2);

        assertEquals(1.0f, object.getAlpha(2));
    }

    private static final class ObservedObject extends IsoObject {
        private int writes;

        @Override
        public void setAlpha(int playerIndex, float alpha) {
            super.setAlpha(playerIndex, alpha);
            writes++;
        }
    }
}
