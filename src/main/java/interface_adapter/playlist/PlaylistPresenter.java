package interface_adapter.playlist;

import entity.Playlist;
import use_case.playlist.PlaylistOutputBoundary;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class PlaylistPresenter implements PlaylistOutputBoundary {
    private final PlaylistViewModel viewModel;

    public PlaylistPresenter(PlaylistViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @Override
    public void prepareSuccessView(List<Playlist> playlists, UUID selectedId) {
        final List<PlaylistViewModel.Entry> entries = playlists.stream()
                .map(playlist -> new PlaylistViewModel.Entry(
                        playlist.getId(), playlist.getName(), playlist.getTracks()))
                .collect(Collectors.toList());
        viewModel.setPlaylists(entries, selectedId);
    }

    @Override
    public void prepareFailView(String error) {
        viewModel.setError(error);
    }
}
