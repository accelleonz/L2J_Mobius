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
package events.RedLibra;

import java.sql.Connection;
import java.sql.PreparedStatement;

import org.l2jmobius.commons.database.DatabaseFactory;
import org.l2jmobius.gameserver.entity.Location;
import org.l2jmobius.gameserver.entity.World;
import org.l2jmobius.gameserver.entity.actor.Npc;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.item.enums.ItemProcessType;
import org.l2jmobius.gameserver.mechanics.events.EventType;
import org.l2jmobius.gameserver.mechanics.events.ListenerRegisterType;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterEvent;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterType;
import org.l2jmobius.gameserver.mechanics.events.holders.OnDailyReset;
import org.l2jmobius.gameserver.mechanics.script.LongTimeEvent;
import org.l2jmobius.gameserver.mechanics.skill.SkillCaster;
import org.l2jmobius.gameserver.mechanics.skill.holders.SkillHolder;
import org.l2jmobius.gameserver.mechanics.variables.AccountVariables;
import org.l2jmobius.gameserver.network.NpcStringId;
import org.l2jmobius.gameserver.network.enums.ChatType;

/**
 * This class handles the logic for the {@code Red Libra} event.<br>
 * It manages the progression and mechanics of this specific long-term game event.
 * @URL https://4ga.me/3OsQCDf
 * @author Mobius, Tanatos
 */
public class RedLibra extends LongTimeEvent
{
	// NPCs
	private static final int RED = 34210;
	private static final int GREEN = 34211;
	private static final int BLACK = 34212;
	private static final int PINK = 34213;
	private static final int BLUE = 34214;
	private static final int BLUE_TWIN = 34550;
	
	// Items
	private static final int STONE_OF_DESTINY = 17722;
	
	// Skills
	private static final SkillHolder GREEN_BUFF = new SkillHolder(32266, 1);
	private static final SkillHolder RED_BUFF = new SkillHolder(32264, 1);
	
	// Misc
	private static final String STONE_OF_DESTINY_VAR = "STONE_OF_DESTINY_RECEIVED";
	private static final String GREEN_BUFF_VAR = "GREEN_BUFF_RECEIVED";
	private static final int PLAYER_MIN_LEVEL = 105;
	private static final int RED_BUFF_PRICE = 100000000;
	private static final Location ERATON_LOC = new Location(147342, 23750, -1984);
	private static final Location RIBO_LOC = new Location(85421, 148635, -3480);
	private static final Location JOACHIM_LOC = new Location(146509, 26753, -2200);
	private static final Location CAMP_LOC = new Location(81000, 148797, -3456);
	private static final int SHOUT_DELAY = 300000; // 5 minutes
	
	/**
	 * Private constructor for the {@code RedLibra} class.<br>
	 * This prevents other classes from creating new instances of this event.<br>
	 * It initializes the required NPCs and talk IDs during class loading.
	 */
	private RedLibra()
	{
		addStartNpc(RED, GREEN, BLACK, PINK, BLUE, BLUE_TWIN);
		addFirstTalkId(RED, GREEN, BLACK, PINK, BLUE, BLUE_TWIN);
		addTalkId(RED, GREEN, BLACK, PINK, BLUE, BLUE_TWIN);
		addSpawnId(BLUE_TWIN);
		addVariableToClear(STONE_OF_DESTINY_VAR, GREEN_BUFF_VAR);
	}
	
	/**
	 * Starts the shouting of Blue's twin in town.
	 * @param npc The spawned twin.
	 */
	@Override
	public void onSpawn(Npc npc)
	{
		startScriptTimer("SHOUT", SHOUT_DELAY, npc, null, true);
	}
	
	/**
	 * Makes Blue's twin invite the players around to the Red Libra camp.
	 * @param event The name of the timer.
	 * @param npc The twin that shouts.
	 * @param player Always {@code null}.
	 */
	@Override
	public void onTimerEvent(String event, Npc npc, Player player)
	{
		npc.broadcastSay(ChatType.NPC_GENERAL, NpcStringId.THE_RED_LIBRA_GUILD_HAS_ARRIVED_IN_ADEN_TALK_TO_ME_IF_YOU_WANT_TO_FIND_THEM);
	}
	
	/**
	 * Handles the logic for specific Red Libra events.<br>
	 * It returns the appropriate HTML content based on the provided event name.
	 * @param event The unique identifier for the event to trigger.
	 * @param npc The {@code Npc} entity involved in the event.
	 * @param player The {@code Player} entity interacting with the event.
	 * @return A {@code String} containing the HTML text or {@code null}.
	 */
	@Override
	public String onEvent(String event, Npc npc, Player player)
	{
		String htmltext = null;
		switch (event)
		{
			case "34210-1.htm":
			case "34210-2.htm":
			case "34210-3.htm":
			case "34210-4.htm":
			case "34210-5.htm":
			case "34211-1.htm":
			case "34211-2.htm":
			case "34211-3.htm":
			case "34211-4.htm":
			case "34211-5.htm":
			case "34211-6.htm":
			case "34212-1.htm":
			case "34212-2.htm":
			case "34212-3.htm":
			case "34212-4.htm":
			case "34212-5.htm":
			case "34212-6.htm":
			case "34212-7.htm":
			case "34212-8.htm":
			case "34212-9.htm":
			case "34212-10.htm":
			case "34212-23.htm":
			case "34214-1.htm":
			case "34214-2.htm":
			case "34214-3.htm":
			case "34214-4.htm":
			case "34214-5.htm":
			case "34214-6.htm":
			case "34550-1.htm":
			case "34550-2.htm":
			{
				htmltext = event;
				break;
			}
			case "freeStone":
			{
				if (npc.getId() != RED)
				{
					break;
				}
				
				final AccountVariables variables = player.getAccountVariables();
				if (variables.getBoolean(STONE_OF_DESTINY_VAR, false))
				{
					player.sendMessage("This account has already received a gift. The gift can only be given once per account");
					htmltext = "34210-stoneGiven.htm";
					break;
				}
				
				variables.set(STONE_OF_DESTINY_VAR, true);
				variables.storeMe();
				giveItems(player, STONE_OF_DESTINY, 1);
				htmltext = "34210-stoneGiven.htm";
				break;
			}
			case "teleport":
			{
				if (npc.getId() != RED)
				{
					break;
				}
				
				player.teleToLocation(ERATON_LOC);
				break;
			}
			case "teleportToRibo":
			{
				if (npc.getId() == GREEN)
				{
					player.teleToLocation(RIBO_LOC);
				}
				break;
			}
			case "teleportToJoachim":
			{
				if (npc.getId() == GREEN)
				{
					player.teleToLocation(JOACHIM_LOC);
				}
				break;
			}
			case "teleportToCamp":
			{
				if (npc.getId() == BLUE_TWIN)
				{
					player.teleToLocation(CAMP_LOC);
				}
				break;
			}
			case "redBuff":
			{
				if (player.getAdena() < RED_BUFF_PRICE)
				{
					htmltext = "34210-noAdena.htm";
					break;
				}
				
				SkillCaster.triggerCast(player, player, RED_BUFF.getSkill());
				player.reduceAdena(ItemProcessType.FEE, RED_BUFF_PRICE, npc, true);
				htmltext = "34210-buffGiven.htm";
				break;
			}
			case "greenBuff":
			{
				if (npc.getId() != GREEN)
				{
					break;
				}
				
				if (player.getLevel() < PLAYER_MIN_LEVEL)
				{
					htmltext = "34211-noLevel.htm";
					break;
				}
				
				// A buff that still runs would start a second hourly chain.
				final AccountVariables variables = player.getAccountVariables();
				if (variables.getBoolean(GREEN_BUFF_VAR, false) || player.isAffectedBySkill(GREEN_BUFF.getSkillId()))
				{
					player.sendMessage("This account has already received a gift today or the last one is still active. Resets every day at 06:30.");
					htmltext = "34211-buffGiven.htm";
					break;
				}
				
				variables.set(GREEN_BUFF_VAR, true);
				variables.storeMe();
				SkillCaster.triggerCast(player, player, GREEN_BUFF.getSkill());
				htmltext = "34211-buffGiven.htm";
				break;
			}
			default:
			{
				break;
			}
		}
		
		return htmltext;
	}
	
	/**
	 * Handles the dialogue when a {@code Player} speaks to an {@code Npc} for the first time.<br>
	 * It determines which HTML file to display based on the NPC's ID.
	 * @param npc The {@code Npc} that is being spoken to.
	 * @param player The {@code Player} who initiated the conversation.
	 * @return A {@code String} representing the name of the HTML dialogue file.
	 */
	@Override
	public String onFirstTalk(Npc npc, Player player)
	{
		return npc.getId() + "-1.htm";
	}
	
	/**
	 * Handles the logic for the daily server reset.<br>
	 * This method clears specific account variables for both online and offline players.<br>
	 * It checks if the current time is within the valid event period before proceeding.
	 * @param event The {@code OnDailyReset} event object containing reset details.
	 */
	@RegisterEvent(EventType.ON_DAILY_RESET)
	@RegisterType(ListenerRegisterType.GLOBAL)
	public void onDailyReset(OnDailyReset event)
	{
		if (!isEventPeriod())
		{
			return;
		}
		
		// Update data for offline players.
		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("DELETE FROM account_gsdata WHERE var = ? AND account_name NOT IN (SELECT account_name FROM characters WHERE online = 1)"))
		{
			ps.setString(1, GREEN_BUFF_VAR);
			ps.executeUpdate();
		}
		catch (Exception e)
		{
			LOGGER.warning(getClass().getSimpleName() + ": Could not reset variables: " + e.getMessage());
		}
		
		// Update data for online players.
		for (Player player : World.getPlayers())
		{
			player.getAccountVariables().remove(GREEN_BUFF_VAR);
		}
		
		LOGGER.info(getClass().getSimpleName() + " has been reset.");
	}
	
	/**
	 * This is the main entry point for the {@code RedLibra} class.<br>
	 * It initializes a new instance of the event.
	 * @param args Command line arguments passed to the application.
	 */
	public static void main(String[] args)
	{
		new RedLibra();
	}
}
