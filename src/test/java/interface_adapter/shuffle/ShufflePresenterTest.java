package interface_adapter.shuffle;

import entity.Playlist;
import entity.Song;
import interface_adapter.playlist.PlaylistPresenter;
import interface_adapter.playlist.PlaylistViewModel;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShufflePresenterTest {
    private final PlaylistViewModel viewModel = new PlaylistViewModel();
    private final ShufflePresenter presenter =
            new ShufflePresenter(new PlaylistPresenter(viewModel));
    private final List<String> events = new ArrayList<>();

    @Test
    void presentsUpdatedOrderAndSelection() {
        final Song first = new Song("one", "First", "Artist", "Album", 180, null);
        final Song second = new Song("two", "Second", "Artist", "Album", 200, null);
        final List<Song> shuffledTracks = Arrays.asList(second, first);
        final Playlist selected = new Playlist("Road Trip", shuffledTracks);
        final Playlist other = new Playlist("Other", Collections.emptyList());
        viewModel.addListener(event -> events.add(event.getPropertyName()));

        presenter.prepareSuccessView(Arrays.asList(other, selected), selected.getId());

        assertEquals(selected.getId(), viewModel.getSelectedId());
        assertEquals(2, viewModel.getEntries().size());
        assertEquals(other.getId(), viewModel.getEntries().get(0).getId());
        final PlaylistViewModel.Entry entry = viewModel.getEntries().get(1);
        assertEquals(selected.getId(), entry.getId());
        assertEquals(selected.getName(), entry.getName());
        assertEquals(shuffledTracks, entry.getTracks());
        assertEquals(Collections.singletonList("playlists"), events);
    }

    @Test
    void presentsErrorWithoutChangingPlaylistState() {
        final Playlist playlist = new Playlist("Road Trip", Collections.emptyList());
        presenter.prepareSuccessView(Collections.singletonList(playlist), playlist.getId());
        viewModel.addListener(event -> events.add(event.getPropertyName()));

        presenter.prepareFailView("Playlist no longer exists.");

        assertEquals("Playlist no longer exists.", viewModel.getError());
        assertEquals(playlist.getId(), viewModel.getSelectedId());
        assertEquals(1, viewModel.getEntries().size());
        assertEquals(playlist.getId(), viewModel.getEntries().get(0).getId());
        assertEquals(Collections.singletonList("error"), events);
    }
}