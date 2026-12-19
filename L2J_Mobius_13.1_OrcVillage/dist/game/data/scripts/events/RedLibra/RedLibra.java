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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.l2jmobius.commons.database.DatabaseFactory;
import org.l2jmobius.gameserver.data.enums.CategoryType;
import org.l2jmobius.gameserver.data.xml.CategoryData;
import org.l2jmobius.gameserver.data.xml.ClassListData;
import org.l2jmobius.gameserver.data.xml.ExperienceData;
import org.l2jmobius.gameserver.data.xml.SkillTreeData;
import org.l2jmobius.gameserver.entity.Location;
import org.l2jmobius.gameserver.entity.World;
import org.l2jmobius.gameserver.entity.actor.Npc;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.actor.enums.creature.Race;
import org.l2jmobius.gameserver.entity.actor.enums.player.PlayerClass;
import org.l2jmobius.gameserver.entity.actor.enums.player.SubclassInfoType;
import org.l2jmobius.gameserver.entity.item.enums.ItemProcessType;
import org.l2jmobius.gameserver.mechanics.events.EventType;
import org.l2jmobius.gameserver.mechanics.events.ListenerRegisterType;
import org.l2jmobius.gameserver.mechanics.events.annotations.Id;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterEvent;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterType;
import org.l2jmobius.gameserver.mechanics.events.holders.OnDailyReset;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.npc.OnNpcMenuSelect;
import org.l2jmobius.gameserver.mechanics.script.LongTimeEvent;
import org.l2jmobius.gameserver.mechanics.skill.SkillCaster;
import org.l2jmobius.gameserver.mechanics.skill.holders.SkillHolder;
import org.l2jmobius.gameserver.mechanics.variables.AccountVariables;
import org.l2jmobius.gameserver.network.NpcStringId;
import org.l2jmobius.gameserver.network.SystemMessageId;
import org.l2jmobius.gameserver.network.enums.ChatType;
import org.l2jmobius.gameserver.network.serverpackets.AcquireSkillList;
import org.l2jmobius.gameserver.network.serverpackets.ExSubjobInfo;
import org.l2jmobius.gameserver.network.serverpackets.NpcHtmlMessage;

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
	private static final int CHAOS_POMANDER = 37375;
	
	// Skills
	private static final SkillHolder GREEN_BUFF = new SkillHolder(32266, 1);
	private static final SkillHolder RED_BUFF = new SkillHolder(32264, 1);
	
	// Misc
	private static final String STONE_OF_DESTINY_VAR = "STONE_OF_DESTINY_RECEIVED";
	private static final String GREEN_BUFF_VAR = "GREEN_BUFF_RECEIVED";
	private static final int PLAYER_MIN_LEVEL = 105;
	private static final List<PlayerClass> DUAL_CLASSES = new ArrayList<>();
	static
	{
		DUAL_CLASSES.addAll(Arrays.asList(PlayerClass.AEORE_CARDINAL, PlayerClass.AEORE_EVA_SAINT, PlayerClass.AEORE_SHILLIEN_SAINT));
		DUAL_CLASSES.addAll(Arrays.asList(PlayerClass.FEOH_ARCHMAGE, PlayerClass.FEOH_SOULTAKER, PlayerClass.FEOH_MYSTIC_MUSE, PlayerClass.FEOH_STORM_SCREAMER, PlayerClass.FEOH_SOUL_HOUND));
		DUAL_CLASSES.addAll(Arrays.asList(PlayerClass.ISS_HIEROPHANT, PlayerClass.ISS_SWORD_MUSE, PlayerClass.ISS_SPECTRAL_DANCER, PlayerClass.ISS_DOOMCRYER));
		DUAL_CLASSES.addAll(Arrays.asList(PlayerClass.OTHELL_ADVENTURER, PlayerClass.OTHELL_WIND_RIDER, PlayerClass.OTHELL_GHOST_HUNTER, PlayerClass.OTHELL_FORTUNE_SEEKER));
		DUAL_CLASSES.addAll(Arrays.asList(PlayerClass.SIGEL_PHOENIX_KNIGHT, PlayerClass.SIGEL_HELL_KNIGHT, PlayerClass.SIGEL_EVA_TEMPLAR, PlayerClass.SIGEL_SHILLIEN_TEMPLAR));
		DUAL_CLASSES.addAll(Arrays.asList(PlayerClass.TYRR_DUELIST, PlayerClass.TYRR_DREADNOUGHT, PlayerClass.TYRR_TITAN, PlayerClass.TYRR_GRAND_KHAVATARI, PlayerClass.TYRR_DOOMBRINGER));
		DUAL_CLASSES.addAll(Arrays.asList(PlayerClass.WYNN_ARCANA_LORD, PlayerClass.WYNN_ELEMENTAL_MASTER, PlayerClass.WYNN_SPECTRAL_MASTER));
		DUAL_CLASSES.addAll(Arrays.asList(PlayerClass.YUL_SAGITTARIUS, PlayerClass.YUL_MOONLIGHT_SENTINEL, PlayerClass.YUL_GHOST_SENTINEL, PlayerClass.YUL_TRICKSTER));
	}
	private static final int REAWAKEN_PRICE = 300000000;
	private static final int RED_BUFF_PRICE = 100000000;
	private static final Location ERATON_LOC = new Location(147342, 23750, -1984);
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
			case "reawakenDualclass":
			{
				htmltext = getReawakenPage(player, "34211-reawaken.htm");
				break;
			}
			case "reawakenConfirm":
			{
				htmltext = getReawakenPage(player, "34211-reawakenList.htm");
				break;
			}
			case "reawaken_SIXTH_SIGEL_GROUP":
			case "reawaken_SIXTH_TIR_GROUP":
			case "reawaken_SIXTH_OTHEL_GROUP":
			case "reawaken_SIXTH_YR_GROUP":
			case "reawaken_SIXTH_FEOH_GROUP":
			case "reawaken_SIXTH_IS_GROUP":
			case "reawaken_SIXTH_WYNN_GROUP":
			case "reawaken_SIXTH_EOLH_GROUP":
			{
				final CategoryType cType = CategoryType.valueOf(event.replace("reawaken_", ""));
				final StringBuilder sb = new StringBuilder();
				final NpcHtmlMessage html = getNpcHtmlMessage(player, npc, "34211-reawakenClassList.htm");
				for (PlayerClass dualClass : getDualClasses(player, cType))
				{
					final int classId = dualClass.getId();
					sb.append("<button value=\"" + ClassListData.getInstance().getClass(classId).getClassName() + "\" action=\"bypass -h menu_select?ask=1&reply=" + classId + "\" width=\"200\" height=\"31\" back=\"L2UI_CT1.HtmlWnd_DF_Awake_Down\" fore=\"L2UI_CT1.HtmlWnd_DF_Awake\"><br>");
				}
				
				html.replace("%dualclassList%", sb.toString());
				player.sendPacket(html);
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
	 * Checks whether a player can re-awaken the dual class.
	 * @param player The player that talks to Green.
	 * @param page The page for a player that can re-awaken.
	 * @return The page to show, {@code null} if the inventory is too full.
	 */
	private static String getReawakenPage(Player player, String page)
	{
		if (!player.hasDualClass() || (player.getLevel() < 85) || !player.isDualClassActive() || !player.isAwakenedClass())
		{
			return "34211-noDual.htm";
		}
		
		if (player.getAdena() < REAWAKEN_PRICE)
		{
			return "34211-noAdena.htm";
		}
		
		if (player.isTransformed() || player.hasSummon())
		{
			return "34211-noTransform.htm";
		}
		
		if (!player.isInventoryUnder80(true) || (player.getWeightPenalty() >= 2))
		{
			player.sendPacket(SystemMessageId.NOT_ENOUGH_SPACE_IN_THE_INVENTORY);
			player.sendMessage("Not enough space in the inventory. Unable to process this request until your inventory's weight and slot count are less than 80 percent of capacity.");
			return null;
		}
		
		return page;
	}
	
	/**
	 * Handles the logic when a player interacts with an NPC menu.<br>
	 * This method specifically processes requests for reawakening dual classes.<br>
	 * It checks requirements like level, adena, and inventory space before updating the player's class.<br>
	 * If successful, it updates the player's active class and provides rewards.
	 * @param event The {@code OnNpcMenuSelect} event containing the talker, NPC, and request details.
	 */
	@RegisterEvent(EventType.ON_NPC_MENU_SELECT)
	@RegisterType(ListenerRegisterType.NPC)
	@Id(GREEN)
	public void onNpcMenuSelect(OnNpcMenuSelect event)
	{
		final Player player = event.getTalker();
		final int level = player.getLevel();
		if ((event.getAsk() != 1) || !player.hasDualClass() || (level < 85) || !player.isDualClassActive() || !player.isAwakenedClass() || (player.getAdena() < REAWAKEN_PRICE) || player.isTransformed() || player.hasSummon() || !player.isInventoryUnder80(true) || (player.getWeightPenalty() >= 2))
		{
			return;
		}
		
		final int classId = event.getReply();
		if (!getDualClasses(player, null).contains(PlayerClass.getPlayerClass(classId)))
		{
			return;
		}
		
		final Npc npc = event.getNpc();
		player.reduceAdena(ItemProcessType.FEE, REAWAKEN_PRICE, npc, true);
		
		final int classIndex = player.getClassIndex();
		if (player.modifySubClass(classIndex, classId, true))
		{
			player.abortCast();
			player.stopAllEffectsExceptThoseThatLastThroughDeath();
			player.stopAllEffects();
			player.getCubicList().stopAll();
			player.setActiveClass(classIndex);
			player.sendPacket(new ExSubjobInfo(player, SubclassInfoType.CLASS_CHANGED));
			player.sendPacket(getNpcHtmlMessage(player, npc, "34211-reawakenSuccess.htm"));
			SkillTreeData.getInstance().cleanSkillUponChangeClass(player);
			player.restoreDualSkills();
			player.sendPacket(new AcquireSkillList(player));
			player.sendSkillList();
			takeItems(player, CHAOS_POMANDER, -1);
			giveItems(player, CHAOS_POMANDER, 2);
		}
		
		addExpAndSp(player, (ExperienceData.getInstance().getExpForLevel(level) + 1) - player.getExp(), 0);
	}
	
	/**
	 * Retrieves a list of valid dual classes for a specific player.<br>
	 * It filters out the player's current class and any non-Ertheia races.<br>
	 * Only classes belonging to the sixth class group are included.
	 * @param player The {@code Player} object to check for eligibility.
	 * @return A {@code List} of available {@code PlayerClass} objects.
	 */
	public List<PlayerClass> getAvailableDualclasses(Player player)
	{
		final List<PlayerClass> dualClasses = new ArrayList<>();
		final PlayerClass currentClass = player.getPlayerClass();
		for (PlayerClass playerClass : PlayerClass.values())
		{
			if ((playerClass != currentClass) && (playerClass.getRace() != Race.ERTHEIA) && CategoryData.getInstance().isInCategory(CategoryType.SIXTH_CLASS_GROUP, playerClass.getId()))
			{
				dualClasses.add(playerClass);
			}
		}
		
		return dualClasses;
	}
	
	/**
	 * Retrieves a list of valid dual classes for a specific player.<br>
	 * It filters out the player's current base and dual classes.<br>
	 * If a category is provided, it only includes classes within that category.
	 * @param player The {@code Player} object to check.
	 * @param cType The {@code CategoryType} to filter by, or {@code null} for all categories.
	 * @return A {@code List} of available {@code PlayerClass} objects.
	 */
	private List<PlayerClass> getDualClasses(Player player, CategoryType cType)
	{
		final List<PlayerClass> tempList = new ArrayList<>();
		final int baseClassId = player.getBaseClass();
		final int dualClassId = player.getPlayerClass().getId();
		for (PlayerClass temp : DUAL_CLASSES)
		{
			final int tempId = temp.getId();
			if ((tempId != baseClassId) && (tempId != dualClassId) && ((cType == null) || CategoryData.getInstance().isInCategory(cType, tempId)))
			{
				tempList.add(temp);
			}
		}
		
		return tempList;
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
	 * Retrieves the HTML message for a specific NPC interaction.<br>
	 * This method loads the content from a file and creates an {@code NpcHtmlMessage}.<br>
	 * It returns {@code null} if the requested file cannot be found.
	 * @param player The {@code Player} who is interacting with the NPC.
	 * @param npc The {@code Npc} entity providing the message.
	 * @param fileName The name of the HTML file to load.
	 * @return An {@code NpcHtmlMessage} object containing the loaded text, or {@code null}.
	 */
	private NpcHtmlMessage getNpcHtmlMessage(Player player, Npc npc, String fileName)
	{
		final String text = getHtm(player, fileName);
		if (text == null)
		{
			LOGGER.info("Cannot find HTML file for " + RedLibra.class.getSimpleName() + " AI: " + fileName);
			return null;
		}
		
		final NpcHtmlMessage html = new NpcHtmlMessage(npc.getObjectId());
		
		html.setHtml(text);
		return html;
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
