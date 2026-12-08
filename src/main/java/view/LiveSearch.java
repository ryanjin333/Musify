package view;

import java.util.function.BooleanSupplier;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

final class LiveSearch implements DocumentListener {
  private static final int TYPING_DELAY_MS = 500;
  private final JTextField input;
  private final Runnable clearResults;
  private final BooleanSupplier busy;
  private final Runnable search;
  private final Timer debounce;
  private boolean ready;

  LiveSearch(JTextField input, Runnable clearResults, BooleanSupplier busy, Runnable search) {
    this.input = input;
    this.clearResults = clearResults;
    this.busy = busy;
    this.search = search;
    debounce = new Timer(TYPING_DELAY_MS, event -> submit());
    debounce.setRepeats(false);
    input.getDocument().addDocumentListener(this);
    input.addActionListener(event -> submit());
  }

  void schedule() {
    cancel();
    if (!input.getText().trim().isEmpty()) {
      debounce.restart();
    }
    clearResults.run();
  }

  void cancel() {
    debounce.stop();
    ready = false;
  }

  private void submit() {
    debounce.stop();
    ready = !input.getText().trim().isEmpty();
    if (ready) {
      clearResults.run();
      runIfReady();
    }
  }

  void runIfReady() {
    if (ready && !busy.getAsBoolean()) {
      ready = false;
      search.run();
    }
  }

  boolean isPending() {
    return ready || debounce.isRunning();
  }

  @Override
  public void insertUpdate(DocumentEvent event) {
    schedule();
  }

  @Override
  public void removeUpdate(DocumentEvent event) {
    schedule();
  }

  @Override
  public void changedUpdate(DocumentEvent event) {
    schedule();
  }
}
