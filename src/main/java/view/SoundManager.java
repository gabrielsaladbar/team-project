package view;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.awt.Component;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.net.URL;


public class SoundManager {
    private static final String BACKGROUND_MUSIC = "/sounds/royalty_free_chill_shop_music.wav";
    private static final String CLICK_SOUND_INSTALLED = "poker.clickSoundInstalled";
    private Clip clip;
    private Clip clickClip;

    public void installButtonSounds(JComponent root) {
        if (clickClip == null) {
            URL sound = getClass().getResource("/sounds/button_click.wav");
            if (sound == null) {
                return;
            }

            try (AudioInputStream stream = AudioSystem.getAudioInputStream(sound)) {
                Clip loaded = AudioSystem.getClip();
                try {
                    loaded.open(stream);
                    clickClip = loaded;
                } catch (Exception e) {
                    loaded.close();
                    throw e;
                }
            } catch (Exception e) {
                e.printStackTrace();
                return;
            }
        }

        watchButtons(root);
    }

    private void watchButtons(Component component) {
        if (!(component instanceof JComponent)) {
            return;
        }

        JComponent swingComponent = (JComponent) component;
        if (Boolean.TRUE.equals(swingComponent.getClientProperty(CLICK_SOUND_INSTALLED))) {
            return;
        }
        swingComponent.putClientProperty(CLICK_SOUND_INSTALLED, true);

        if (component instanceof JButton) {
            ((JButton) component).addActionListener(event -> {
                clickClip.stop();
                clickClip.setFramePosition(0);
                clickClip.start();
            });
            return;
        }

        swingComponent.addContainerListener(new ContainerAdapter() {
            @Override
            public void componentAdded(ContainerEvent event) {
                watchButtons(event.getChild());
            }
        });

        for (Component child : swingComponent.getComponents()) {
            watchButtons(child);
        }
    }

    public void playBackgroundMusic() {
        playLoop(BACKGROUND_MUSIC);
    }

    public void playLoop(String filePath) {
        try {
            URL url = getClass().getResource(filePath);
            if (url == null) {
                return;
            }
            AudioInputStream audioStream = AudioSystem.getAudioInputStream(url);
            clip = AudioSystem.getClip();
            clip.open(audioStream);
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            clip.start();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void setVolumePercentage(int percentage) {
        if (clip != null && clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gainControl = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            if (percentage <= 0) {
                gainControl.setValue(gainControl.getMinimum());
            } else {
                float dB = (float) (Math.log10(percentage / 100.0) * 20.0);
                float clamped = Math.max(gainControl.getMinimum(), Math.min(gainControl.getMaximum(), dB));
                gainControl.setValue(clamped);
            }
        }
    }
}

