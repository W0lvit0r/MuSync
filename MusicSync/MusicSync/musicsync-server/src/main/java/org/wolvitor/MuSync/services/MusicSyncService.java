package org.wolvitor.MuSync.services;

import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.audio.AudioHeader;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;
import org.jaudiotagger.tag.TagField;
import org.jaudiotagger.tag.vorbiscomment.VorbisCommentTag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.wolvitor.MuSync.entities.*;
import org.wolvitor.MuSync.repos.AmbienceTrackRepository;
import org.wolvitor.MuSync.repos.MusicTrackRepository;
import org.wolvitor.MuSync.repos.SoundboardTrackRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.MuSync.Playlists.MinimalLocalMusicFileDTO;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MusicSyncService {

    private final MusicTrackRepository musicTrackRepository;
    private final AmbienceTrackRepository ambienceTrackRepository;
    private final SoundboardTrackRepository soundboardTrackRepository;

    private final CampaignRepository campaignRepository;

    @Value("${musicsync.music-dir}")
    private String MUSIC_DIR;

    @Value("${musicsync.ambience-dir}")
    private String AMBIENCE_DIR;

    @Value("${musicsync.soundboard-dir}")
    private String SOUNDBOARD_DIR;

    @Value("${musicsync.music-local-dir}")
    private String LOCAL_MUSIC_DIR;

    @Value("${musicsync.ambience-local-dir}")
    private String LOCAL_AMBIENCE_DIR;

    @Value("${musicsync.soundboard-local-dir}")
    private String LOCAL_SOUNDBOARD_DIR;

    @PostConstruct
    public void ensureMediaDirectoriesExist() {
        createDirIfMissing(MUSIC_DIR);
        createDirIfMissing(AMBIENCE_DIR);
        createDirIfMissing(SOUNDBOARD_DIR);
        createDirIfMissing(LOCAL_MUSIC_DIR);
        createDirIfMissing(LOCAL_AMBIENCE_DIR);
        createDirIfMissing(LOCAL_SOUNDBOARD_DIR);
    }

    private void createDirIfMissing(String path) {
        try {
            Path dir = Paths.get(path);
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
                System.out.println("📁 Created directory: " + dir);
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to create directory: " + path, e);
        }
    }


    @Transactional
    public void syncLocalMusicDirectory(Long campaignId, List<MinimalLocalMusicFileDTO> files) {

        List<LocalMusicFile> existingFiles = musicTrackRepository.findLocalTracks(campaignId);
        Campaign campaign = campaignRepository.findById(campaignId).orElseThrow(() -> new RuntimeException("Couldn't find Campaign."));

        // Add or update current files
        for (MinimalLocalMusicFileDTO file : files) {
            if(existingFiles.stream().anyMatch(existing -> existing.getTitle().equals(file.getName()))) {
                LocalMusicFile existingFile = existingFiles.stream().filter(existing -> existing.getTitle().equals(file.getName())).findFirst().get();
                existingFile.setArtist(file.getArtist());
                musicTrackRepository.save(existingFile);
            } else {
                LocalMusicFile newFile = new LocalMusicFile(campaign);
                newFile.setTitle(file.getName());
                newFile.setArtist(file.getArtist());
                newFile.setFileName(file.getName() + ".ogg");
                musicTrackRepository.save(newFile);
                System.out.println("➕ Added new local file: " + file);
            }
        }

        System.out.println("✅ Music folder local sync complete!");
    }

    @Transactional
    public void syncLocalAmbienceDirectory(Long campaignId, List<String> files) {

        List<LocalAmbienceFile> existingFiles = ambienceTrackRepository.findLocalTracks(campaignId);
        Campaign campaign = campaignRepository.findById(campaignId).orElseThrow(() -> new RuntimeException("Couldn't find Campaign."));

        // Add or update current files
        for (String file : files) {
            if(existingFiles.stream().anyMatch(existing -> existing.getTitle().equals(file))) {
                continue;
            } else {
                LocalAmbienceFile newFile = new LocalAmbienceFile(campaign);
                newFile.setTitle(file);
                newFile.setFileName(file + ".ogg");
                ambienceTrackRepository.save(newFile);
                System.out.println("➕ Added new local file: " + file);
            }
        }

        System.out.println("✅ Ambience folder local sync complete!");
    }

    @Transactional
    public void syncLocalSoundboardDirectory(Long campaignId, List<String> files) {

        List<LocalSoundboardFile> existingFiles = soundboardTrackRepository.findLocalTracks(campaignId);
        Campaign campaign = campaignRepository.findById(campaignId).orElseThrow(() -> new RuntimeException("Couldn't find Campaign."));

        // Add or update current files
        for (String file : files) {
            if(existingFiles.stream().anyMatch(existing -> existing.getTitle().equals(file))) {
                continue;
            } else {
                LocalSoundboardFile newFile = new LocalSoundboardFile(campaign);
                newFile.setTitle(file);
                newFile.setFileName(file + ".ogg");
                soundboardTrackRepository.save(newFile);
                System.out.println("➕ Added new local file: " + file);
            }
        }

        System.out.println("✅ Soundboard folder local sync complete!");
    }

    @Transactional
    public void syncMusicDirectory() {
        File folder = new File(MUSIC_DIR);
        if (!folder.exists() || !folder.isDirectory()) {
            System.err.println("⚠️ Music folder not found: " + MUSIC_DIR);
            return;
        }

        File[] files = folder.listFiles((dir, name) -> name.toLowerCase().endsWith(".ogg"));
        if (files == null) return;

        Set<String> currentFilenames = Arrays.stream(files)
                .map(File::getName)
                .collect(Collectors.toSet());

        List<MusicFile> dbFiles = musicTrackRepository.findRemoteTracks();
        Map<String, MusicFile> dbByName = dbFiles.stream()
                .collect(Collectors.toMap(
                        MusicFile::getFileName,
                        f -> f,
                        (a, b) -> a // keep first, discard duplicates
                ));


        // Remove missing files
        dbFiles.stream()
                .filter(dbFile -> !currentFilenames.contains(dbFile.getFileName()))
                .forEach(dbFile -> {
                    musicTrackRepository.delete(dbFile);
                    System.out.println("🗑 Removed missing file from DB: " + dbFile.getFileName());
                });

        // Add or update current files
        for (File file : files) {
            try {
                MusicFile existing = dbByName.get(file.getName());
                if (existing != null) {
                    continue;
                } else {
                    AudioFile audioFile = AudioFileIO.read(file);
                    Tag tag = audioFile.getTag();
                    String firstArtist = null;
                    if (tag != null) {
                        firstArtist = tag.getFirst(FieldKey.ARTIST);
                    }

                    MusicFile newFile = new MusicFile();
                    newFile.setFileName(file.getName());
                    newFile.setTitle(file.getName().split("\\.")[0]);
                    newFile.setSize(file.length());
                    newFile.setLastModified(file.lastModified());
                    if (firstArtist != null) {
                        newFile.setArtist(firstArtist);
                    }
                    musicTrackRepository.save(newFile);
                    dbByName.put(file.getName(), newFile);
                    System.out.println("➕ Added new Music file: " + file.getName());
                }
            } catch (Exception e) {
                //TODO: More robust logging at one point
                e.printStackTrace();
            }
        }

        System.out.println("✅ Music folder sync complete!");
    }

    @Transactional
    public void syncSoundboardDirectory() {
        File folder = new File(SOUNDBOARD_DIR);
        if (!folder.exists() || !folder.isDirectory()) {
            System.err.println("⚠️ Soundboard folder not found: " + SOUNDBOARD_DIR);
            return;
        }

        File[] files = folder.listFiles((dir, name) -> name.toLowerCase().endsWith(".ogg"));
        if (files == null) return;

        Set<String> currentFilenames = Arrays.stream(files)
                .map(File::getName)
                .collect(Collectors.toSet());

        List<SoundboardFile> dbFiles = soundboardTrackRepository.findRemoteTracks();
        Map<String, SoundboardFile> dbByName = dbFiles.stream()
                .collect(Collectors.toMap(
                        SoundboardFile::getFileName,
                        f -> f,
                        (a, b) -> a // keep first, discard duplicates
                ));


        // Remove missing files
        dbFiles.stream()
                .filter(dbFile -> !currentFilenames.contains(dbFile.getFileName()))
                .forEach(dbFile -> {
                    soundboardTrackRepository.delete(dbFile);
                    System.out.println("🗑 Removed missing file from DB: " + dbFile.getFileName());
                });

        // Add or update current files
        for (File file : files) {
            try {
                SoundboardFile existing = dbByName.get(file.getName());
                if (existing != null) {
                    continue;
                } else {

                    SoundboardFile newFile = new SoundboardFile();
                    newFile.setFileName(file.getName());
                    newFile.setTitle(file.getName().split("\\.")[0]);
                    newFile.setSize(file.length());
                    newFile.setLastModified(file.lastModified());
                    newFile.setArtist(null);
                    soundboardTrackRepository.save(newFile);
                    dbByName.put(file.getName(), newFile);
                    System.out.println("➕ Added new Soundboard file: " + file.getName());
                }
            } catch (Exception e) {
                //TODO: More robust logging at one point
                e.printStackTrace();
            }
        }

        System.out.println("✅ Soundboard folder sync complete!");
    }

    @Transactional
    public void syncAmbienceDirectory() {
        File folder = new File(AMBIENCE_DIR);
        if (!folder.exists() || !folder.isDirectory()) {
            System.err.println("⚠️ Music folder not found: " + AMBIENCE_DIR);
            return;
        }

        File[] files = folder.listFiles((dir, name) -> name.toLowerCase().endsWith(".ogg"));
        if (files == null) return;

        Set<String> currentFilenames = Arrays.stream(files)
                .map(File::getName)
                .collect(Collectors.toSet());

        List<AmbienceFile> dbFiles = ambienceTrackRepository.findRemoteTracks();
        Map<String, AmbienceFile> dbByName = dbFiles.stream()
                .collect(Collectors.toMap(
                        AmbienceFile::getFileName,
                        f -> f,
                        (a, b) -> a // keep first, discard duplicates
                ));


        // Remove missing files
        dbFiles.stream()
                .filter(dbFile -> !currentFilenames.contains(dbFile.getFileName()))
                .forEach(dbFile -> {
                    ambienceTrackRepository.delete(dbFile);
                    System.out.println("🗑 Removed missing file from DB: " + dbFile.getFileName());
                });

        // Add or update current files
        for (File file : files) {
            try {
                AmbienceFile existing = dbByName.get(file.getName());
                if (existing != null) {
                    continue;
                } else {
                    AudioFile audioFile = AudioFileIO.read(file);
                    Tag tag = audioFile.getTag();
                    String firstArtist = null;
                    if (tag != null) {
                        firstArtist = tag.getFirst(FieldKey.ARTIST);
                    }

                    AmbienceFile newFile = new AmbienceFile();
                    newFile.setFileName(file.getName());
                    newFile.setTitle(file.getName().split("\\.")[0]);
                    newFile.setSize(file.length());
                    newFile.setLastModified(file.lastModified());
                    if (firstArtist != null) {
                        newFile.setArtist(firstArtist);
                    }
                    ambienceTrackRepository.save(newFile);
                    dbByName.put(file.getName(), newFile);
                    System.out.println("➕ Added new Ambience file: " + file.getName());
                }
            } catch (Exception e) {
                //TODO: More robust logging at one point
                e.printStackTrace();
            }
        }

        System.out.println("✅ Ambience folder sync complete!");
    }
}
