package com.nontage.voice;

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.managers.channel.concrete.VoiceChannelManager;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.nontage.PrivateVoiceBot.jda;
import static com.nontage.PrivateVoiceBot.manager;
import static com.nontage.PrivateVoiceBot.voiceTimer;
import static com.nontage.PrivateVoiceBot.config;

public class VoiceChannel {
    private final long channelId;
    private final long guildId;
    private final Set<VoiceUser> invitedUsers;
    private final net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel discordChannel;
    private boolean isPrivate;
    private String name;
    private VoiceUser owner;
    private int userLimit;

    public VoiceChannel(long channelId, VoiceUser owner, String name, net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel discordChannel) {
        this.channelId = channelId;
        this.guildId = owner.getGuildId();
        this.owner = owner;
        this.name = name;
        this.discordChannel = discordChannel;
        this.isPrivate = config.getBoolean("defaultChannelVisibility");
        this.invitedUsers = new HashSet<>();
        this.userLimit = 0;
        voiceTimer.addChannel(guildId, this);
    }

    public long getChannelId() {
        return channelId;
    }

    public VoiceUser getOwner() {
        return owner;
    }

    public void transferOwner(VoiceUser newOwner) {
        if (newOwner.getGuildId() == this.guildId) {
            VoiceChannelManager voiceChannelManager = manager.getDiscordVoiceChannelById(guildId, channelId).getManager();
            inviteUser(owner);
            voiceChannelManager.putMemberPermissionOverride(newOwner.getUserId(), List.of(Permission.VIEW_CHANNEL, Permission.VOICE_CONNECT), new HashSet<>()).queue();
            this.owner = newOwner;
            VoicePersistence.saveGuildChannels(guildId, manager.getGuildChannels(guildId));
        }
    }

    public String getName() {
        return name;
    }

    public void rename(String newName) {
        this.name = newName;
        var discordChannel = manager.getDiscordVoiceChannelById(guildId, channelId);
        if (discordChannel != null) {
            discordChannel.getManager().setName(newName).queue();
            VoicePersistence.saveGuildChannels(guildId, manager.getGuildChannels(guildId));
        } else {
            System.err.println("Channel rename failed: Channel not found for ID " + channelId);
        }
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isPrivate() {
        return isPrivate;
    }

    public void setPrivate(boolean isPrivate) {
        this.isPrivate = isPrivate;
    }

    public void toggleVisibility() {
        isPrivate = !isPrivate;
        var discordChannel = manager.getDiscordVoiceChannelById(guildId, channelId);
        if (isPrivate) {
            discordChannel.getManager().putPermissionOverride(jda.getGuildById(guildId).getPublicRole(), new HashSet<>(), List.of(Permission.VIEW_CHANNEL, Permission.VOICE_CONNECT)).queue();
        } else {
            discordChannel.getManager().putPermissionOverride(jda.getGuildById(guildId).getPublicRole(), List.of(Permission.VIEW_CHANNEL, Permission.VOICE_CONNECT), new HashSet<>()).queue();
        }
        VoicePersistence.saveGuildChannels(guildId, manager.getGuildChannels(guildId));
    }

    public void inviteUser(VoiceUser user) {
        if (user.getGuildId() == this.guildId) {
            invitedUsers.add(user);
            VoiceChannelManager voiceChannelManager = manager.getDiscordVoiceChannelById(guildId, channelId).getManager();
            List<Permission> permissions = List.of(Permission.VIEW_CHANNEL, Permission.VOICE_CONNECT);
            voiceChannelManager.putMemberPermissionOverride(user.getUserId(), permissions, new HashSet<>()).queue();
            VoicePersistence.saveGuildChannels(guildId, manager.getGuildChannels(guildId));
        }
    }

    public void kickUser(VoiceUser user) {
        if (user.getGuildId() != this.guildId) return;
        invitedUsers.remove(user);
        var discordChannel = manager.getDiscordVoiceChannelById(guildId, channelId);
        if (discordChannel == null) return;
        discordChannel.getManager().removePermissionOverride(user.getUserId()).queue();
        Member member = user.getMember();
        if (member != null && member.getVoiceState() != null) {
            var voiceState = member.getVoiceState();
            if (voiceState.getChannel() != null && voiceState.getChannel().getIdLong() == channelId) {
                member.getGuild().kickVoiceMember(member).queue();
            }
        }
        VoicePersistence.saveGuildChannels(guildId, manager.getGuildChannels(guildId));
    }

    public int getUserLimit() {
        return userLimit;
    }

    public void setUserLimit(int userLimit) {
        this.userLimit = userLimit;
        var discordChannel = manager.getDiscordVoiceChannelById(guildId, channelId);
        if (discordChannel != null) {
            discordChannel.getManager().setUserLimit(userLimit).queue();
            VoicePersistence.saveGuildChannels(guildId, manager.getGuildChannels(guildId));
        }
    }

    public Set<VoiceUser> getInvitedUsers() {
        return invitedUsers;
    }

    public net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel getDiscordChannel() {
        return discordChannel;
    }

    public void disable(VoiceGuildManager manager) {
        try {
            manager.getDiscordVoiceChannelById(guildId, channelId).delete().queue();
        } catch (Exception e) {
            System.err.println("Failed to delete channel: " + e.getMessage());
            System.out.println("If you manually delete the channel, please ignore this message.");
        }
        voiceTimer.removeChannel(guildId, channelId);
        manager.removeChannel(guildId, channelId);
    }
}