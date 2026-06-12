package com.nontage.voice;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.nontage.PrivateVoiceBot;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static com.nontage.PrivateVoiceBot.config;

public class VoiceGuildManager {
    private final Map<Long, Set<VoiceChannel>> guildChannels = new HashMap<>();
    private final Map<Long, Set<VoiceUser>> guildUsers = new HashMap<>();

    public Set<VoiceChannel> getGuildChannels(long guildId) {
        return guildChannels.computeIfAbsent(guildId, k -> new HashSet<>());
    }

    public Set<VoiceUser> getGuildUsers(long guildId) {
        return guildUsers.computeIfAbsent(guildId, k -> new HashSet<>());
    }

    protected void addChannel(long guildId, VoiceChannel channel) {
        getGuildChannels(guildId).add(channel);
        VoicePersistence.saveGuildChannels(guildId, getGuildChannels(guildId));
    }

    protected void removeChannel(long guildId, long channelId) {
        getGuildChannels(guildId).removeIf(channel -> channel.getChannelId() == channelId);
        VoicePersistence.deleteChannelData(guildId, channelId);
    }

    public VoiceChannel getChannelById(long guildId, long channelId) {
        return getGuildChannels(guildId).stream()
                .filter(channel -> channel.getChannelId() == channelId)
                .findFirst()
                .orElse(null);
    }

    protected void addUser(long guildId, VoiceUser user) {
        getGuildUsers(guildId).add(user);
    }

    protected void removeUser(long guildId, long userId) {
        getGuildUsers(guildId).removeIf(user -> user.getUserId() == userId);
    }

    public Optional<VoiceUser> getUserById(long guildId, long userId) {
        return getGuildUsers(guildId).stream()
                .filter(user -> user.getUserId() == userId)
                .findFirst();
    }

    public net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel getDiscordVoiceChannelById(long guildId, long channelId) {
        return Objects.requireNonNull(PrivateVoiceBot.jda.getGuildById(guildId)).getVoiceChannelById(channelId);
    }

    public void removeExceptionChannel(long guildId) {
        boolean removeExceptionChannels = config.getBoolean("removeExceptionChannels");
        if (!removeExceptionChannels) {
            return;
        }
        try {
            Long categoryId = config.getMap("privateVoiceCategoryId", Long.class, Long.class).get(guildId);
            if (categoryId == null) {
                //System.out.println("No category ID found for guild ID: " + guildId);
                return;
            }
            var guild = PrivateVoiceBot.jda.getGuildById(guildId);
            if (guild == null) {
                System.out.println("Guild not found for ID: " + guildId);
                return;
            }
            var category = guild.getCategoryById(categoryId);
            if (category == null) {
                System.out.println("Category not found for ID: " + categoryId);
                return;
            }

            Set<Long> persistedChannelIds = new HashSet<>();
            File persistenceFile = new File("guilds/" + guildId + ".json");
            if (persistenceFile.exists()) {
                try (FileReader reader = new FileReader(persistenceFile)) {
                    Type type = new TypeToken<List<Map<String, Object>>>() {}.getType();
                    List<Map<String, Object>> data = new Gson().fromJson(reader, type);
                    if (data != null) {
                        for (Map<String, Object> channelData : data) {
                            Object channelIdObj = channelData.get("channelId");
                            System.out.println("Raw channelId from JSON: " + channelIdObj + " (type: " + channelIdObj.getClass().getSimpleName() + ")");
                            long channelId;
                            if (channelIdObj instanceof String) {
                                channelId = Long.parseLong((String) channelIdObj);
                            } else if (channelIdObj instanceof Number) {
                                channelId = ((Number) channelIdObj).longValue();
                            } else {
                                System.err.println("Invalid channelId format: " + channelIdObj);
                                continue;
                            }
                            persistedChannelIds.add(channelId);
                            System.out.println("Parsed channelId: " + channelId);
                        }
                    }
                } catch (IOException e) {
                    System.err.println("Failed to load persisted channels for guild ID: " + guildId + ", error: " + e.getMessage());
                }
            }

            System.out.println("Persisted channel IDs for guild " + guildId + ": " + persistedChannelIds);

            Map<Long, Long> privateVoiceChannelIds = config.getMap("privateVoiceChannelId", Long.class, Long.class);

            category.getChannels().forEach(channel -> {
                try {
                    System.out.println("Checking channel: " + channel.getName() + " (ID: " + channel.getIdLong() + ")");
                    if (channel.getType().isAudio() &&
                        !persistedChannelIds.contains(channel.getIdLong()) &&
                        !privateVoiceChannelIds.containsValue(channel.getIdLong())) {
                        System.out.println("Deleting channel: " + channel.getName() + " (ID: " + channel.getIdLong() + ") - not in config or persisted IDs");
                        channel.delete().queue();
                        System.out.println("Removed exception channel: " + channel.getName());
                    } else {
                        System.out.println("Skipping channel: " + channel.getName() + " (ID: " + channel.getIdLong() + ") - in config or persisted IDs");
                    }
                } catch (Exception e) {
                    System.err.println("Failed to remove channel ID: " + channel.getId() + ", error: " + e.getMessage());
                }
            });
        } catch (Exception e) {
            System.err.println("Error processing guild ID: " + guildId + ", error: " + e.getMessage());
        }
    }
}