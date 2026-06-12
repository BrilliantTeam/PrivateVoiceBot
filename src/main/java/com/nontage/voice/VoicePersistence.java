package com.nontage.voice;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import com.nontage.PrivateVoiceBot;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.lang.reflect.Type;

public class VoicePersistence {
    private static final String BASE_DIR = "guilds";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    static {
        new File(BASE_DIR).mkdirs();
    }

    public static void saveGuildChannels(long guildId, Set<VoiceChannel> channels) {
        File file = getGuildFile(guildId);
        File tempFile = new File(file.getPath() + ".tmp");
        List<Map<String, Object>> data = new ArrayList<>();
        for (VoiceChannel channel : channels) {
            System.out.println("Saving channel ID: " + channel.getChannelId());
            Map<String, Object> channelData = new HashMap<>();
            channelData.put("channelId", String.valueOf(channel.getChannelId()));
            channelData.put("name", channel.getName());
            channelData.put("isPrivate", channel.isPrivate());
            channelData.put("userLimit", channel.getUserLimit());
            channelData.put("ownerId", String.valueOf(channel.getOwner().getUserId()));
            List<String> invitedIds = new ArrayList<>();
            for (VoiceUser invited : channel.getInvitedUsers()) {
                invitedIds.add(String.valueOf(invited.getUserId()));
            }
            channelData.put("invitedUsers", invitedIds);
            data.add(channelData);
        }
        try (Writer writer = new FileWriter(tempFile, StandardCharsets.UTF_8)) {
            GSON.toJson(data, writer);
            System.out.println("Saved channels to temp file: " + tempFile.getPath());
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        if (file.exists()) {
            file.delete();
        }
        tempFile.renameTo(file);
        System.out.println("Saved channels to file: " + file.getPath());
    }

    public static void loadGuildChannels(Guild guild, VoiceGuildManager manager) {
        File file = getGuildFile(guild.getIdLong());
        if (!file.exists()) return;
        try (Reader reader = new FileReader(file, StandardCharsets.UTF_8)) {
            Type type = new TypeToken<List<Map<String, Object>>>() {}.getType();
            List<Map<String, Object>> data = GSON.fromJson(reader, type);
            if (data == null) {
                System.err.println("No data found in file: " + file.getPath());
                return;
            }
            for (Map<String, Object> channelData : data) {
                long channelId = Long.parseLong((String) channelData.get("channelId"));
                String name = (String) channelData.get("name");
                boolean isPrivate = (Boolean) channelData.get("isPrivate");
                int userLimit = ((Number) channelData.get("userLimit")).intValue();
                long ownerId = Long.parseLong((String) channelData.get("ownerId"));

                net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel discordChannel = guild.getVoiceChannelById(channelId);
                if (discordChannel == null) {
                    System.out.println("Voice channel not found for ID: " + channelId + ", skipping.");
                    continue;
                }

                VoiceUser owner = manager.getUserById(guild.getIdLong(), ownerId).orElse(null);
                if (owner == null) {
                    Member member = guild.getMemberById(ownerId);
                    if (member == null) {
                        System.err.println("Member not found for ownerId: " + ownerId + ", skipping channel: " + channelId);
                        continue;
                    }
                    owner = new VoiceUser(member, guild.getIdLong(), manager);
                }

                VoiceChannel channel = new VoiceChannel(channelId, owner, name, discordChannel);
                channel.setPrivate(isPrivate);
                channel.setUserLimit(userLimit);

                @SuppressWarnings("unchecked")
                List<String> invitedIds = (List<String>) channelData.get("invitedUsers");
                for (String id : invitedIds) {
                    long userId = Long.parseLong(id);
                    VoiceUser invited = manager.getUserById(guild.getIdLong(), userId).orElse(null);
                    if (invited == null) {
                        Member invitedMember = guild.getMemberById(userId);
                        if (invitedMember == null) {
                            System.err.println("Invited member not found for userId: " + userId + ", skipping.");
                            continue;
                        }
                        invited = new VoiceUser(invitedMember, guild.getIdLong(), manager);
                    }
                    channel.inviteUser(invited);
                }

                manager.addChannel(guild.getIdLong(), channel);
            }
        } catch (IOException e) {
            System.err.println("Failed to read file: " + file.getPath() + ", error: " + e.getMessage());
            e.printStackTrace();
        } catch (com.google.gson.JsonSyntaxException e) {
            System.err.println("Failed to parse JSON file: " + file.getPath() + ", error: " + e.getMessage());
            File backup = new File(file.getPath() + ".backup");
            file.renameTo(backup);
            System.out.println("Backed up invalid JSON file to: " + backup.getPath());
        }
    }

    public static void deleteChannelData(long guildId, long channelId) {
        Set<VoiceChannel> channels = new HashSet<>(PrivateVoiceBot.manager.getGuildChannels(guildId));
        channels.removeIf(c -> c.getChannelId() == channelId);
        saveGuildChannels(guildId, channels);
    }

    private static File getGuildFile(long guildId) {
        return new File(BASE_DIR + "/" + guildId + ".json");
    }
}