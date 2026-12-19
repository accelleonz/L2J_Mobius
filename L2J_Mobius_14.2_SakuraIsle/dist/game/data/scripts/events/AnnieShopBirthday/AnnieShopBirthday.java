/*
 * Copyright (c) 2013 L2jMobius
 * 
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 * 
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 * 
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package events.AnnieShopBirthday;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

import org.l2jmobius.commons.threads.ThreadPool;
import org.l2jmobius.gameserver.data.xml.DailyMissionData;
import org.l2jmobius.gameserver.data.xml.SkillData;
import org.l2jmobius.gameserver.entity.actor.Npc;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.actor.holders.player.DailyMissionDataHolder;
import org.l2jmobius.gameserver.entity.item.holders.ItemHolder;
import org.l2jmobius.gameserver.managers.ScriptManager;
import org.l2jmobius.gameserver.mechanics.events.EventType;
import org.l2jmobius.gameserver.mechanics.events.ListenerRegisterType;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterEvent;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterType;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.player.OnPlayerLogin;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.player.OnPlayerLogout;
import org.l2jmobius.gameserver.mechanics.script.LongTimeEvent;
import org.l2jmobius.gameserver.mechanics.script.Quest;
import org.l2jmobius.gameserver.mechanics.skill.BuffInfo;
import org.l2jmobius.gameserver.mechanics.skill.enums.SkillFinishType;
import org.l2jmobius.gameserver.mechanics.variables.AccountVariables;
import org.l2jmobius.gameserver.network.enums.ChatType;
import org.l2jmobius.gameserver.network.serverpackets.MagicSkillUse;
import org.l2jmobius.gameserver.network.serverpackets.NpcHtmlMessage;

import events.AnnieShopBirthday.ColorfulNymphs.ColorfulNymphs;

/**
 * Annie's Store, the Lineage 2 Birthday event.<br>
 * Annie gives a gift, an hourly reward buff and entry to the Colorful Nymphs garden.<br>
 * Clan missions pay birthday coins while the event runs.
 * @author Notorion
 */
public class AnnieShopBirthday extends LongTimeEvent
{
	// NPC
	private static final int ANNIE = 34814;
	
	// Items
	private static final int ANNIES_GIFT = 83646;
	private static final int BIRTHDAY_COIN = 83653;
	private static final int MAPLE_CAKE = 83655;
	
	// Birthday buff, one reward for each of its levels
	private static final int BIRTHDAY_BUFF = 62400;
	private static final int BIRTHDAY_BUFF_MAX_LEVEL = 3;
	private static final int BIRTHDAY_BUFF_TIME = 3600000;
	
	// Misc
	private static final int MIN_LEVEL = 105;
	private static final String GIFT_VAR = "ANNIE_BIRTHDAY_GIFT"; // Start date of the event the gift was taken in.
	private static final int MISSION_COIN_COUNT = 100;
	private static final int[] MISSIONS =
	{
		1101,
		1103,
		1104,
		1105,
		1106,
		1107,
		1108,
		1109,
		1110,
		1111,
		1112,
		1113,
		1114
	};
	private static final int[] FIREWORKS =
	{
		62024,
		62025,
		62026,
		62027,
		62028
	};
	private static final String[] SHOUTS =
	{
		"An amazing Colorful Nymphs event is held to celebrate the Lineage 2 birthday!",
		"Let's celebrate the Lineage 2 birthday together!",
		"We've prepared lots of gifts for the Lineage 2 birthday!"
	};
	
	private final Map<Integer, ScheduledFuture<?>> _buffTasks = new ConcurrentHashMap<>();
	
	private AnnieShopBirthday()
	{
		addStartNpc(ANNIE);
		addFirstTalkId(ANNIE);
		addTalkId(ANNIE);
		addSpawnId(ANNIE);
	}
	
	@Override
	protected void startEvent()
	{
		super.startEvent();
		for (int missionId : MISSIONS)
		{
			for (DailyMissionDataHolder mission : DailyMissionData.getInstance().getDailyMissionData(missionId))
			{
				mission.getRewards().add(new ItemHolder(BIRTHDAY_COIN, MISSION_COIN_COUNT));
			}
		}
	}
	
	@Override
	protected void stopEvent()
	{
		// No new gifts, buffs or gardens while the event closes.
		_active = false;
		for (ScheduledFuture<?> task : _buffTasks.values())
		{
			task.cancel(false);
		}
		
		_buffTasks.clear();
		getGarden().stopEvent();
		
		for (int missionId : MISSIONS)
		{
			for (DailyMissionDataHolder mission : DailyMissionData.getInstance().getDailyMissionData(missionId))
			{
				mission.getRewards().removeIf(reward -> reward.getId() == BIRTHDAY_COIN);
			}
		}
		
		super.stopEvent();
	}
	
	@Override
	public void onSpawn(Npc npc)
	{
		startScriptTimer("SHOUT", 300000, npc, null, true);
	}
	
	@Override
	public void onTimerEvent(String event, Npc npc, Player player)
	{
		if (event.equals("SHOUT"))
		{
			npc.broadcastSay(ChatType.NPC_GENERAL, SHOUTS[getRandom(SHOUTS.length)]);
			startScriptTimer("FIREWORK", 1000, npc, null);
		}
		else
		{
			npc.broadcastPacket(new MagicSkillUse(npc, npc, FIREWORKS[getRandom(FIREWORKS.length)], 1, 0, 0));
		}
	}
	
	@Override
	public String onFirstTalk(Npc npc, Player player)
	{
		return "34814-01.htm";
	}
	
	@Override
	public String onEvent(String event, Npc npc, Player player)
	{
		if (!isEventPeriod() || (npc.getId() != ANNIE))
		{
			return null;
		}
		
		switch (event)
		{
			case "34814-02.htm":
			case "34814-gift.htm":
			case "34814-buff.htm":
			{
				return event;
			}
			case "34814-party.htm":
			{
				showParty(npc, player);
				return null;
			}
			case "getGift":
			{
				final long eventStart = getStartDate().getTime();
				final AccountVariables variables = player.getAccountVariables();
				if ((player.getLevel() < MIN_LEVEL) || (variables.getLong(GIFT_VAR, 0) == eventStart))
				{
					return "34814-nogift.htm";
				}
				
				variables.set(GIFT_VAR, eventStart);
				variables.storeMe();
				giveItems(player, ANNIES_GIFT, 1);
				return "34814-giftok.htm";
			}
			case "getBuff":
			{
				if (player.getLevel() < MIN_LEVEL)
				{
					return "34814-nobuff.htm";
				}
				
				player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, BIRTHDAY_BUFF);
				applyBirthdayBuff(player, 1);
				return "34814-buffok.htm";
			}
			case "enterGarden":
			{
				return getGarden().enterGarden(player);
			}
			default:
			{
				return "34814-01.htm";
			}
		}
	}
	
	/**
	 * Continues the reward of a birthday buff that was saved at logout.
	 * @param event The player login event.
	 */
	@RegisterEvent(EventType.ON_PLAYER_LOGIN)
	@RegisterType(ListenerRegisterType.GLOBAL_PLAYERS)
	public void onPlayerLogin(OnPlayerLogin event)
	{
		if (!isEventPeriod())
		{
			return;
		}
		
		final Player player = event.getPlayer();
		final BuffInfo buff = player.getEffectList().getBuffInfoBySkillId(BIRTHDAY_BUFF);
		if (buff != null)
		{
			scheduleReward(player, buff.getSkill().getLevel(), buff.getTime() * 1000L);
		}
	}
	
	@RegisterEvent(EventType.ON_PLAYER_LOGOUT)
	@RegisterType(ListenerRegisterType.GLOBAL_PLAYERS)
	public void onPlayerLogout(OnPlayerLogout event)
	{
		final ScheduledFuture<?> task = _buffTasks.remove(event.getPlayer().getObjectId());
		if (task != null)
		{
			task.cancel(false);
		}
	}
	
	private void applyBirthdayBuff(Player player, int level)
	{
		SkillData.getInstance().getSkill(BIRTHDAY_BUFF, level).applyEffects(player, player);
		player.broadcastPacket(new MagicSkillUse(player, player, BIRTHDAY_BUFF, level, 0, 0));
		scheduleReward(player, level, BIRTHDAY_BUFF_TIME);
	}
	
	private void scheduleReward(Player player, int level, long delay)
	{
		final ScheduledFuture<?> oldTask = _buffTasks.put(player.getObjectId(), ThreadPool.schedule(() -> giveBuffReward(player, level), delay));
		if (oldTask != null)
		{
			oldTask.cancel(false);
		}
	}
	
	/**
	 * Pays one hour of the birthday buff and continues with its next level.
	 * @param player The {@code Player} with the buff.
	 * @param level The buff level that ended.
	 */
	private void giveBuffReward(Player player, int level)
	{
		_buffTasks.remove(player.getObjectId());
		if (!isEventPeriod() || !player.isOnline())
		{
			return;
		}
		
		if (!player.isDead() && player.isInventoryUnder90(false))
		{
			giveItems(player, BIRTHDAY_COIN, 22);
			giveItems(player, MAPLE_CAKE, 1);
		}
		
		if (level < BIRTHDAY_BUFF_MAX_LEVEL)
		{
			applyBirthdayBuff(player, level + 1);
		}
	}
	
	private ColorfulNymphs getGarden()
	{
		return (ColorfulNymphs) ScriptManager.getInstance().getScript(ColorfulNymphs.class.getSimpleName());
	}
	
	private void showParty(Npc npc, Player player)
	{
		final NpcHtmlMessage html = new NpcHtmlMessage(npc.getObjectId());
		html.setHtml(getHtm(player, "34814-party.htm"));
		html.replace("%COLORFUL_BOX%", getHtm(player, "34814-party-colorful.htm"));
		html.replace("%DANCING_BOX%", getEventHtm(player, "DancingParty", "34814-party-dancing.htm"));
		html.replace("%RED_LIBRA_TEXT%", getEventHtm(player, "RedLibra", "34814-party-redlibra.htm"));
		player.sendPacket(html);
	}
	
	/**
	 * Retrieves the dialog part of another event.
	 * @param player The {@code Player} who reads it.
	 * @param eventName The script name of the event.
	 * @param fileName The HTML file of the part.
	 * @return The HTML, or an empty text when the event is not running.
	 */
	private String getEventHtm(Player player, String eventName, String fileName)
	{
		final Quest event = ScriptManager.getInstance().getScript(eventName);
		return (event instanceof LongTimeEvent) && ((LongTimeEvent) event).isEventPeriod() ? getHtm(player, fileName) : "";
	}
	
	public static void main(String[] args)
	{
		new AnnieShopBirthday();
	}
}
