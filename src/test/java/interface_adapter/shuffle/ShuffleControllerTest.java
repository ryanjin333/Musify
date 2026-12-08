package interface_adapter.shuffle;

import org.junit.jupiter.api.Test;
import use_case.shuffle.ShuffleInputBoundary;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShuffleControllerTest {
    @Test
    void forwardsShuffleRequest() {
        final RecordingInteractor interactor = new RecordingInteractor();
        final ShuffleController controller = new ShuffleController(interactor);
        final UUID playlistId = UUID.randomUUID();

        controller.shuffle("owner", playlistId);

        assertEquals("owner", interactor.username);
        assertEquals(playlistId, interactor.playlistId);
        assertEquals(1, interactor.calls);
    }

    private static final class RecordingInteractor implements ShuffleInputBoundary {
        private String username;
        private UUID playlistId;
        private int calls;

        @Override
        public void execute(String username, UUID playlistId) {
            this.username = username;
            this.playlistId = playlistId;
            calls++;
        }
    }
}