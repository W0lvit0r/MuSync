package org.wolvitor.MuSync.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.wolvitor.dtos.MuSync.Playlists.PlaylistSendDTO;
import org.wolvitor.dtos.MuSync.Playlists.PlaylistWriteDTO;
import org.wolvitor.dtos.MuSync.Playlists.MusicTrackDTO;
import org.wolvitor.MuSync.entities.LocalMusicFile;
import org.wolvitor.MuSync.entities.MusicFile;
import org.wolvitor.MuSync.entities.Playlist;
import org.wolvitor.MuSync.entities.MusicTrack;
import org.wolvitor.enums.SourceType;
import org.wolvitor.MuSync.repos.PlaylistRepository;
import org.wolvitor.common.services.CampaignService;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PlaylistService {

    @Autowired
    private final PlaylistRepository playlistRepository;

    @Autowired
    private final TrackService trackService;

    @Autowired
    private final CampaignService campaignService;

    public List<PlaylistSendDTO> getAllPlaylistOfCampaign(Long campaignid) {
        List<Playlist> entities = playlistRepository.findByCampaignId(campaignid);
        List<PlaylistSendDTO> dtos = new ArrayList<>();

        for(Playlist playlist : entities) {
            dtos.add(entityToSendDTO(playlist));
        }

        return dtos;
    }

    public PlaylistSendDTO getPlaylistById(Long id) {
        return entityToSendDTO(playlistRepository.findById(id).orElse(null));
    }

    public PlaylistSendDTO savePlaylist(PlaylistWriteDTO dto, Long campaignId) {
        return entityToSendDTO(playlistRepository.save(writeDTOToEntity(dto, campaignId)));
    }

    public PlaylistSendDTO updatePlaylist(PlaylistWriteDTO dto, Long playlistId) {
        Playlist original = playlistRepository.findById(playlistId).orElseThrow();

        List<MusicTrack> songs = new ArrayList<>(
                dto.getSongIds().stream()
                        .map(trackService::findById)
                        .toList() // safe now, we wrap it
        );

        original.setSongs(songs);
        original.setTitle(dto.getName());

        Playlist saved = playlistRepository.save(original);

        return entityToSendDTO(saved);
    }

    public void deletePlaylistById(Long playlistId) {
        playlistRepository.deleteById(playlistId);
    }

    private PlaylistSendDTO entityToSendDTO (Playlist entity) {
        PlaylistSendDTO dto = new PlaylistSendDTO();
        dto.setName(entity.getTitle());
        dto.setId(entity.getId());
        List<MusicTrackDTO> songs = new ArrayList<>();

        for(MusicTrack musicTrack : entity.getSongs()) {
            if(musicTrack instanceof MusicFile mf) {
                songs.add(new MusicTrackDTO(musicTrack.getId(), musicTrack.getTitle(), musicTrack.getFileName(), mf.getArtist(), SourceType.REMOTE));
            } else if (musicTrack instanceof LocalMusicFile lmf) {
                songs.add(new MusicTrackDTO(musicTrack.getId(), musicTrack.getTitle(), musicTrack.getFileName(), lmf.getArtist(), SourceType.LOCAL));
            }
        }
        dto.setSongs(songs);
        return dto;
    }

    private Playlist writeDTOToEntity (PlaylistWriteDTO dto, Long campaignid) {
        Playlist entity = new Playlist();
        entity.setTitle(dto.getName());
        entity.setCampaign(campaignService.getCampaignEntityById(campaignid));
        List<MusicTrack> songs = new ArrayList<>();

        for (Long songId : dto.getSongIds()) {
            songs.add(trackService.findById(songId));
        }

        entity.setSongs(songs);
        return entity;
    }

}
