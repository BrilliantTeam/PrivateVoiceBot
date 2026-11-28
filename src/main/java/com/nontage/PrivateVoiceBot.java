package com.nontage;

import com.nontage.commands.AboutCommand;
import com.nontage.commands.SetUpCommand;
import com.nontage.commands.VoiceCommand;
import com.nontage.listeners.ChannelDelete;
import com.nontage.listeners.ChannelUpdateName;
import com.nontage.listeners.GuildVoiceUpdate;
import com.nontage.listeners.SlashCommandInteraction;
import com.nontage.utils.SimpleYaml;
import com.nontage.utils.SlashCommand;
import com.nontage.utils.VoiceTimer;
import com.nontage.voice.VoiceGuildManager;
import com.nontage.voice.VoicePersistence;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.utils.MemberCachePolicy;
import net.dv8tion.jda.api.utils.cache.CacheFlag;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public class PrivateVoiceBot {
    public static final Set<GatewayIntent> INTENTS =
            Collections.unmodifiableSet(EnumSet.of(GatewayIntent.GUILD_VOICE_STATES));

    public static SimpleYaml config;
    public static VoiceGuildManager manager;
    public static JDA jda;
    public static VoiceTimer voiceTimer;

    public static void main(String[] args) {
        config = new SimpleYaml("PrivateVoiceBot", "config.yml");
        try {
            jda = JDABuilder.createLight(config.getString("token"), INTENTS)
                    .setMemberCachePolicy(MemberCachePolicy.VOICE)
                    .enableCache(CacheFlag.VOICE_STATE, CacheFlag.MEMBER_OVERRIDES)
                    .addEventListeners(new GuildVoiceUpdate(), new SlashCommandInteraction(), new ChannelDelete(), new ChannelUpdateName())
                    .build();
            System.out.println("Initiation JDA...");
            manager = new VoiceGuildManager();
            voiceTimer = new VoiceTimer();
            voiceTimer.start();
            jda.awaitReady();
            System.out.println("JDA Loaded!");
            SlashCommand.register(new VoiceCommand(), new AboutCommand(), new SetUpCommand());
            jda.getGuilds().forEach(guild -> {
                VoicePersistence.loadGuildChannels(guild, manager);
                manager.removeExceptionChannel(guild.getIdLong());
            });
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("If the exception is not associated with config, please ignore this message.");
            System.err.println("Error: Config file not found or invalid token or invalid values, please check your config.yml\nPath: " + config.getFilePath());
        }
    }
}