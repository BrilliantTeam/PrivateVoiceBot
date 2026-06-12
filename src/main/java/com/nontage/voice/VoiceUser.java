package com.nontage.voice;

import com.nontage.PrivateVoiceBot;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Member;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import static com.nontage.PrivateVoiceBot.config;

public class VoiceUser {
    private final Member member;
    private final long userId;
    private final long guildId;
    private final VoiceGuildManager manager;

    public VoiceUser(Member member, long guildId, VoiceGuildManager manager) {
        this.member = member;
        this.userId = member.getIdLong();
        this.guildId = guildId;
        this.manager = manager;
        manager.addUser(guildId, this);
    }

    public Member getMember() {
        return member;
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
                        if (this.member.getVoiceState() != null && this.member.getVoiceState().inAudioChannel()) {
                            voiceChannel.getGuild().moveVoiceMember(this.member, voiceChannel).queue(
                                success -> System.out.println("Moved member " + member.getId() + " to channel " + voiceChannel.getId()),
                                failure -> System.err.println("Failed to move member: " + failure.getMessage())
                            );
                        } else {
                            System.out.println("Member " + member.getId() + " is not in an audio channel, skipping move.");
                        }
                        voiceChannel.getManager()
                                .putMemberPermissionOverride(member.getIdLong(),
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