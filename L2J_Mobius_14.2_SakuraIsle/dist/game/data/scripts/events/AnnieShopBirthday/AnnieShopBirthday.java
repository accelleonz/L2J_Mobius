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
import org.l2jmobius.gameserver.entity.actor.Npc;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.data.xml.DailyMissionData;
import org.l2jmobius.gameserver.entity.actor.holders.player.DailyMissionDataHolder;
import org.l2jmobius.gameserver.entity.item.holders.ItemHolder;
import org.l2jmobius.gameserver.managers.ScriptManager;
import org.l2jmobius.gameserver.mechanics.events.EventType;
import org.l2jmobius.gameserver.mechanics.events.ListenerRegisterType;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterEvent;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterType;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.player.OnPlayerLogout;
import org.l2jmobius.gameserver.mechanics.script.LongTimeEvent;
import org.l2jmobius.gameserver.mechanics.script.Quest;
import org.l2jmobius.gameserver.mechanics.skill.Skill;
import org.l2jmobius.gameserver.mechanics.skill.enums.SkillFinishType;
import org.l2jmobius.gameserver.mechanics.skill.holders.SkillHolder;
import org.l2jmobius.gameserver.network.enums.ChatType;
import org.l2jmobius.gameserver.network.serverpackets.MagicSkillUse;
import org.l2jmobius.gameserver.network.serverpackets.NpcHtmlMessage;

import events.AnnieShopBirthday.ColorfulNymphs.ColorfulNymphs;

/**
 * Event Manager Annie (34814) - Anniversary hub linking Colorful Nymphs, Dancing Party, Coin Store, Gift and Celebration Buff.
 * @author Notorion
 */
public class AnnieShopBirthday extends LongTimeEvent
{
	// NPCs
	private static final int ANNIE = 34814;
	private static final int SHOUT_INTERVAL = 300000; // 5 minutes
	private static final int FIREWORK_DELAY = 1000; // 1 second after shout
	private static final int[] FIREWORK_SKILLS =
	{
		62024, // Red
		62025, // Gold
		62026, // Blue
		62027, // Pink
		62028  // White
	};
	private static final String[] ANNIE_SHOUTS =
	{
		"An amazing Colorful Nymphs event is held to celebrate the Lineage 2 birthday!",
		"Let's celebrate the Lineage 2 birthday together!",
		"We've prepared lots of gifts for the Lineage 2 birthday!"
	};
	private int _fireworkIndex = 0;
	
	// Items
	private static final int ANNIES_GIFT = 83646;
	private static final int BIRTHDAY_COIN = 83653;
	private static final int MAPLE_CAKE = 83655;
	private static final int BIRTHDAY_COIN_COUNT = 22;
	private static final int MAPLE_CAKE_COUNT = 1;
	
	// Skills
	private static final int BIRTHDAY_BUFF_ID = 62400;
	private static final int BIRTHDAY_BUFF_MAX_LEVEL = 3;
	private static final long BIRTHDAY_BUFF_INTERVAL = 3600000L; // 1 hour
	private static final SkillHolder[] BIRTHDAY_BUFFS =
	{
		null,
		new SkillHolder(BIRTHDAY_BUFF_ID, 1),
		new SkillHolder(BIRTHDAY_BUFF_ID, 2),
		new SkillHolder(BIRTHDAY_BUFF_ID, 3)
	};
	
	// Requirements & account variable
	private static final int MIN_LEVEL = 105;
	private static final String GIFT_ACCOUNT_VAR = "ANNIE_BIRTHDAY_GIFT"; // Start date of the event the gift was taken in.
	
	private final Map<Integer, ScheduledFuture<?>> _buffTasks = new ConcurrentHashMap<>();
	
	private AnnieShopBirthday()
	{
		addStartNpc(ANNIE);
		addFirstTalkId(ANNIE);
		addTalkId(ANNIE);
		addSpawnId(ANNIE);
	}
	
	@Override
	public void onSpawn(Npc npc)
	{
		if (npc.getId() == ANNIE)
		{
			cancelScriptTimer("ANNIE_SHOUT", npc, null);
			startScriptTimer("ANNIE_SHOUT", SHOUT_INTERVAL, npc, null, true);
		}
	}
	
	private static final int[] BIRTHDAY_CLAN_MISSION_IDS =
	{
		1101, 1103, 1104, 1105, 1106, 1107, 1108, 1109, 1110, 1111, 1112, 1113, 1114
	};
	private static final int BIRTHDAY_CLAN_MISSION_COIN_COUNT = 100;
	
	@Override
	protected void startEvent()
	{
		super.startEvent();
		for (int missionId : BIRTHDAY_CLAN_MISSION_IDS)
		{
			for (DailyMissionDataHolder holder : DailyMissionData.getInstance().getDailyMissionData(missionId))
			{
				boolean exists = false;
				for (ItemHolder reward : holder.getRewards())
				{
					if (reward.getId() == BIRTHDAY_COIN)
					{
						exists = true;
						break;
					}
				}
				if (!exists)
				{
					holder.getRewards().add(new ItemHolder(BIRTHDAY_COIN, BIRTHDAY_CLAN_MISSION_COIN_COUNT));
				}
			}
		}
	}
	
	@Override
	protected void stopEvent()
	{
		for (ScheduledFuture<?> task : _buffTasks.values())
		{
			if (task != null)
			{
				task.cancel(false);
			}
		}
		_buffTasks.clear();
		final Quest script = ScriptManager.getInstance().getScript("ColorfulNymphs");
		if (script instanceof ColorfulNymphs)
		{
			((ColorfulNymphs) script).stopEvent();
		}
		for (int missionId : BIRTHDAY_CLAN_MISSION_IDS)
		{
			for (DailyMissionDataHolder holder : DailyMissionData.getInstance().getDailyMissionData(missionId))
			{
				holder.getRewards().removeIf(r -> r.getId() == BIRTHDAY_COIN);
			}
		}
		super.stopEvent();
	}
	
	@RegisterEvent(EventType.ON_PLAYER_LOGOUT)
	@RegisterType(ListenerRegisterType.GLOBAL_PLAYERS)
	public void onPlayerLogout(OnPlayerLogout event)
	{
		final Player player = event.getPlayer();
		if (player != null)
		{
			cancelBuffTask(player.getObjectId());
		}
	}
	
	@Override
	public String onFirstTalk(Npc npc, Player player)
	{
		return showMainHtml(npc, player);
	}
	
	@Override
	public void onTimerEvent(String event, Npc npc, Player player)
	{
		onEvent(event, npc, player);
	}
	
	@Override
	public String onEvent(String event, Npc npc, Player player)
	{
		if ("ANNIE_SHOUT".equals(event))
		{
			if ((npc == null) || !npc.isSpawned() || !isEventPeriod())
			{
				cancelScriptTimer("ANNIE_SHOUT", npc, null);
				return null;
			}
			npc.broadcastSay(ChatType.NPC_GENERAL, ANNIE_SHOUTS[getRandom(ANNIE_SHOUTS.length)]);
			startScriptTimer("ANNIE_FIREWORK", FIREWORK_DELAY, npc, null);
			return null;
		}
		if ("ANNIE_FIREWORK".equals(event))
		{
			if ((npc == null) || !npc.isSpawned() || !isEventPeriod())
			{
				return null;
			}
			final int skillId = FIREWORK_SKILLS[_fireworkIndex % FIREWORK_SKILLS.length];
			_fireworkIndex = (_fireworkIndex + 1) % FIREWORK_SKILLS.length;
			npc.broadcastPacket(new MagicSkillUse(npc, npc, skillId, 1, 0, 0));
			return null;
		}
		if ((player == null) || (npc == null) || (npc.getId() != ANNIE))
		{
			return null;
		}
		
		switch (event)
		{
			case "34814-01.htm":
			{
				return showMainHtml(npc, player);
			}
			case "34814-party.htm":
			{
				return showPartyHtml(npc, player);
			}
			case "34814-02.htm":
			case "34814-gift.htm":
			case "34814-buff.htm":
			{
				return event;
			}
			case "getGift":
			{
				return handleGetGift(npc, player);
			}
			case "getBuff":
			{
				return handleGetBuff(player);
			}
			case "enterGarden":
			{
				final Quest script = ScriptManager.getInstance().getScript("ColorfulNymphs");
				if (!(script instanceof ColorfulNymphs))
				{
					return showMainHtml(npc, player);
				}
				return ((ColorfulNymphs) script).enterGarden(player);
			}
			default:
			{
				return showMainHtml(npc, player);
			}
		}
	}
	
	private String handleGetGift(Npc npc, Player player)
	{
		final long eventStart = getStartDate().getTime();
		if ((player.getLevel() < MIN_LEVEL) || (player.getAccountVariables().getLong(GIFT_ACCOUNT_VAR, 0) == eventStart))
		{
			return "34814-nogift.htm";
		}
		player.getAccountVariables().set(GIFT_ACCOUNT_VAR, eventStart);
		player.getAccountVariables().storeMe();
		giveItems(player, ANNIES_GIFT, 1);
		return "34814-giftok.htm";
	}
	
	private String handleGetBuff(Player player)
	{
		if (player.getLevel() < MIN_LEVEL)
		{
			return "34814-nobuff.htm";
		}
		cancelBuffTask(player.getObjectId());
		player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, BIRTHDAY_BUFF_ID);
		applyBirthdayBuff(player, 1);
		return "34814-buffok.htm";
	}
	
	private void applyBirthdayBuff(Player player, int level)
	{
		if ((player == null) || !player.isOnline() || (level < 1) || (level > BIRTHDAY_BUFF_MAX_LEVEL))
		{
			return;
		}
		final Skill buff = BIRTHDAY_BUFFS[level].getSkill();
		if (buff != null)
		{
			buff.applyEffects(player, player);
			player.broadcastPacket(new MagicSkillUse(player, player, BIRTHDAY_BUFF_ID, level, 0, 0));
		}
		final int playerId = player.getObjectId();
		final ScheduledFuture<?> oldTask = _buffTasks.put(playerId, ThreadPool.schedule(() -> onBirthdayBuffTick(player, level), BIRTHDAY_BUFF_INTERVAL));
		if (oldTask != null)
		{
			oldTask.cancel(false);
		}
	}
	
	private void onBirthdayBuffTick(Player player, int currentLevel)
	{
		final int playerId = (player == null) ? 0 : player.getObjectId();
		_buffTasks.remove(playerId);
		if ((player == null) || !player.isOnline() || !isEventPeriod())
		{
			return;
		}
		if (!player.isDead() && player.isInventoryUnder90(false))
		{
			giveItems(player, BIRTHDAY_COIN, BIRTHDAY_COIN_COUNT);
			giveItems(player, MAPLE_CAKE, MAPLE_CAKE_COUNT);
		}
		if (currentLevel < BIRTHDAY_BUFF_MAX_LEVEL)
		{
			applyBirthdayBuff(player, currentLevel + 1);
		}
	}
	
	private void cancelBuffTask(int playerId)
	{
		final ScheduledFuture<?> task = _buffTasks.remove(playerId);
		if (task != null)
		{
			task.cancel(false);
		}
	}
	
	private String showMainHtml(Npc npc, Player player)
	{
		String content = getHtm(player, "34814-01.htm");
		if (content == null)
		{
			return null;
		}
		final String colorfulButton = (ScriptManager.getInstance().getScript("ColorfulNymphs") instanceof ColorfulNymphs) ? "<font color=\"ff6868\"><Button ALIGN=LEFT ICON=\"NORMAL\" action=\"bypass -h Script AnnieShopBirthday 34814-02.htm\">Ask about the Colorful Nymphs</Button></font>" : "";
		content = content.replace("%COLORFUL_BUTTON%", colorfulButton).replace("%objectId%", String.valueOf(npc.getObjectId()));
		final NpcHtmlMessage html = new NpcHtmlMessage(npc.getObjectId());
		html.setHtml(content);
		player.sendPacket(html);
		return null;
	}
	
	private String showPartyHtml(Npc npc, Player player)
	{
		String content = getHtm(player, "34814-party.htm");
		if (content == null)
		{
			return null;
		}
		final String colorfulBox = (ScriptManager.getInstance().getScript("ColorfulNymphs") instanceof ColorfulNymphs) ? getOptionalHtm(player, "34814-party-colorful.htm") : "";
		final String dancingBox = isSubEventActive("DancingParty") ? getOptionalHtm(player, "34814-party-dancing.htm") : "";
		final String redLibraText = isSubEventActive("RedLibra") ? getOptionalHtm(player, "34814-party-redlibra.htm") : "";
		content = content.replace("%COLORFUL_BOX%", colorfulBox).replace("%DANCING_BOX%", dancingBox).replace("%RED_LIBRA_TEXT%", redLibraText);
		final NpcHtmlMessage html = new NpcHtmlMessage(npc.getObjectId());
		html.setHtml(content);
		player.sendPacket(html);
		return null;
	}
	
	private String getOptionalHtm(Player player, String fileName)
	{
		final String html = getHtm(player, fileName);
		return (html != null) ? html : "";
	}
	
	private boolean isSubEventActive(String scriptName)
	{
		final Quest script = ScriptManager.getInstance().getScript(scriptName);
		return (script instanceof LongTimeEvent) && ((LongTimeEvent) script).isEventPeriod();
	}
	
	public static void main(String[] args)
	{
		new AnnieShopBirthday();
	}
}