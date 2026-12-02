package org.monarchinitiative.phenotefx.model;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.monarchinitiative.phenol.base.PhenolRuntimeException;
import org.monarchinitiative.phenotefx.gui.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

public class Settings {
    private static final Logger LOGGER = LoggerFactory.getLogger(Settings.class);
    private static final String BIOCURATOR_ID_KEY = "biocurator";
    private static final String HPO_JSON_KEY = "hpo.json";
    private static final String DATA_DIR_KEY = "annotation.data.path";
    private static final String settingsFileName = "phenotefx.settings";

    private final String settingsFilePath;
    /* Biocurator bean */
    private final StringProperty bioCuratorIdProperty = new SimpleStringProperty();
    /* Path to current HPO.obo file */
    private final StringProperty hpoFile = new SimpleStringProperty();

    /** Place on the file system where the main files are stored (checked out GitHub repo). */
    private final StringProperty defaultDirectory = new SimpleStringProperty();



    public void setBioCuratorId(String id) {
        if (id != null && id.contains("\\")) {
            id = id.replace("\\", "");
        }
        this.bioCuratorIdProperty.setValue(id);
        saveToFile();
    }

    public String getBioCuratorId() {
        return this.bioCuratorIdProperty.getValue();
    }

    public final String getHpoFile() {
        return hpoFile.get();
    }

    public final void setHpoFile(String newHpoFile) {
        hpoFile.set(newHpoFile);
        saveToFile();
    }

    public StringProperty hpoFileProperty() {
        return hpoFile;
    }

    public String getAnnotationFileDirectory() {
        return defaultDirectory.getValue();
    }

    public void setDefaultDirectory(String defaultDirectory) {
        this.defaultDirectory.set(defaultDirectory);
        saveToFile();
    }

    public Settings(String path) {
        this.settingsFilePath = path;
        File file = new File(path);
        if (!file.exists()) {
            LOGGER.info("No settings file found at initialization path: {}", path);
            return;
        }

        Properties props = new Properties();
        try (BufferedReader br = Files.newBufferedReader(Path.of(path), StandardCharsets.UTF_8)) {
            props.load(br);
            if (props.containsKey(BIOCURATOR_ID_KEY)) setBioCuratorId(props.getProperty(BIOCURATOR_ID_KEY));
            if (props.containsKey(HPO_JSON_KEY)) setHpoFile(props.getProperty(HPO_JSON_KEY));
            if (props.containsKey(DATA_DIR_KEY)) setDefaultDirectory(props.getProperty(DATA_DIR_KEY));
        } catch (IOException e) {
            LOGGER.error("Error reading settings file: {}", e.getMessage());
        }
    }

    public static Settings fromDefaultPath() {
        File phenoteFXDir = Platform.getPhenoteFXDir();
        if (phenoteFXDir == null) {
            throw new PhenolRuntimeException("Platform.getPhenoteFXDir() returned null");
        }
        LOGGER.info("Reading settings from {}", phenoteFXDir.getAbsoluteFile());
        if (!phenoteFXDir.exists()) {
            boolean created = phenoteFXDir.mkdirs();
            if (!created) {
                LOGGER.error("Failed to create configuration directory: {}", phenoteFXDir.getAbsolutePath());
                throw new PhenolRuntimeException("Could not create configuration directory");
            }
        }

        File settingsFile = new File(phenoteFXDir, settingsFileName);
        if (settingsFile.exists()) {
            LOGGER.info("Opening existing settings file at {}", settingsFile.getAbsolutePath());
        } else {
            LOGGER.info("Settings file does not exist yet. Will be created upon save at {}", settingsFile.getAbsolutePath());
        }

        return new Settings(settingsFile.getAbsolutePath());
    }

    public boolean saveToFile() {
        Properties props = new Properties();
        props.setProperty(BIOCURATOR_ID_KEY, Objects.requireNonNullElse(getBioCuratorId(), ""));
        props.setProperty(HPO_JSON_KEY, Objects.requireNonNullElse(getHpoFile(), ""));
        props.setProperty(DATA_DIR_KEY, Objects.requireNonNullElse(getAnnotationFileDirectory(), ""));
        Path target = Path.of(settingsFilePath);
        Path tmp = null;
        try {
            tmp = Files.createTempFile(target.toAbsolutePath().getParent(), ".settings-", ".tmp");
            try (BufferedWriter bw = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                props.store(bw, "PhenoteFX User Settings");
            }
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            LOGGER.error("Failed to save settings to {}: {}", target, e.getMessage(), e);
            if (tmp != null) { try { Files.deleteIfExists(tmp); } catch (IOException ignored) { } }
            return false;
        }
    }

    public Optional<File> getAnnotationDirectoryIfValid() {
        String d = getAnnotationFileDirectory();
        if (d == null) return Optional.empty();
        File f = new File(d);
        return f.isDirectory() ? Optional.of(f) : Optional.empty();
    }

    @Override
    public String toString() {
        return String.format("%s=%s\n%s=%s\n%s=%s\n",
                BIOCURATOR_ID_KEY, bioCuratorIdProperty.get(),
                HPO_JSON_KEY, getHpoFile(),
                DATA_DIR_KEY, getAnnotationFileDirectory());
    }
}