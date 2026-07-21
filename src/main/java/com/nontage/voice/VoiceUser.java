package com.nontage.voice;

import com.nontage.PrivateVoiceBot;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Member;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import static com.nontage.PrivateVoiceBot.config;

public class VoiceUser {
    private final long userId;
    private final long guildId;
    private final VoiceGuildManager manager;

    public VoiceUser(long userId, long guildId, VoiceGuildManager manager) {
        this.userId = userId;
        this.guildId = guildId;
        this.manager = manager;
        manager.addUser(guildId, this);
    }

    public Member getMember() {
        var guild = PrivateVoiceBot.jda.getGuildById(guildId);
        return guild == null ? null : guild.getMemberById(userId);
    }

    public String getAsMention() {
        return "<@" + userId + ">";
    }

    public long getUserId() {
        return userId;
    }

    public long getGuildId() {
        return guildId;
    }

    public void createChannel(String channelName) {
        Long categoryId = config.getMap("privateVoiceCategoryId", Long.class, Long.class).get(this.guildId);
        if (categoryId != null) {
            String fullChannelName = config.getString("privateVoiceChannelPrefix") + channelName + config.getString("privateVoiceChannelSuffix");
            if (fullChannelName.length() > 25) {
                fullChannelName = fullChannelName.substring(0, 25);
            }
            Objects.requireNonNull(Objects.requireNonNull(PrivateVoiceBot.jda.getGuildById(guildId))
                    .getCategoryById(categoryId))
                    .createVoiceChannel(fullChannelName)
                    .queue(voiceChannel -> {
                        VoiceChannel newChannel = new VoiceChannel(voiceChannel.getIdLong(), this, channelName, voiceChannel);
                        manager.addChannel(guildId, newChannel);
                        Member member = getMember();
                        if (member != null && member.getVoiceState() != null && member.getVoiceState().inAudioChannel()) {
                            voiceChannel.getGuild().moveVoiceMember(member, voiceChannel).queue(
                                success -> System.out.println("Moved member " + userId + " to channel " + voiceChannel.getId()),
                                failure -> System.err.println("Failed to move member: " + failure.getMessage())
                            );
                        } else {
                            System.out.println("Member " + userId + " is not in an audio channel, skipping move.");
                        }
                        voiceChannel.getManager()
                                .putMemberPermissionOverride(userId,
                                        List.of(Permission.VIEW_CHANNEL, Permission.VOICE_CONNECT),
                                        new HashSet<>()).queue();
                    });
        }
    }

    public VoiceChannel getSelfVoiceChannel() {
        for (VoiceChannel channel : manager.getGuildChannels(guildId)) {
            if (channel.getOwner().getUserId() == userId) {
                return channel;
            }
        }
        return null;
    }

    public void leave() {
        manager.removeUser(guildId, userId);
    }
}