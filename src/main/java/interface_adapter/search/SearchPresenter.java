package interface_adapter.search;

import java.util.function.Consumer;
import use_case.search.SearchOutputBoundary;
import use_case.search.SearchOutputData;

/** Presents search outcomes on the thread responsible for the view model. */
public final class SearchPresenter implements SearchOutputBoundary {
  private final SearchViewModel viewModel;
  private final Consumer<Runnable> dispatch;

  /**
   * Creates a presenter with a mechanism for delivering view model updates.
   *
   * @param viewModel the search state to update
   * @param dispatch schedules an update on the view model's owning thread
   */
  public SearchPresenter(SearchViewModel viewModel, Consumer<Runnable> dispatch) {
    this.viewModel = viewModel;
    this.dispatch = dispatch;
  }

  @Override
  public void prepareSuccessView(SearchOutputData outputData) {
    dispatch.accept(() -> viewModel.showResults(outputData.getQuery(), outputData.getSongs()));
  }

  @Override
  public void prepareFailView(String error) {
    dispatch.accept(() -> viewModel.showError(error));
  }
}
