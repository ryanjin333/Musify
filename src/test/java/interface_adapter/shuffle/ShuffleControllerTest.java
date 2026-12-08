package interface_adapter.shuffle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;
import use_case.shuffle.ShuffleInteractor;

class ShuffleControllerTest {
  @Test
  void forwardsPlaybackNavigationAndToggle() {
    final ShuffleController controller = new ShuffleController(
        new ShuffleInteractor(new Random(42)));
    controller.start(3, 2, false);
    assertFalse(controller.hasNext());
    assertTrue(controller.hasPrevious());
    controller.setEnabled(true);
    assertTrue(controller.hasNext());
    final int next = controller.next();
    assertTrue(next < 2);
    assertEquals(2, controller.previous());
    assertEquals(next, controller.next());
    controller.clear();
    assertFalse(controller.hasNext());
    assertFalse(controller.hasPrevious());
  }
}
