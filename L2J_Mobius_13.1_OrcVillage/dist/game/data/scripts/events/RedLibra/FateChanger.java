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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.l2jmobius.gameserver.config.PlayerConfig;
import org.l2jmobius.gameserver.data.xml.ClassListData;
import org.l2jmobius.gameserver.data.xml.SkillData;
import org.l2jmobius.gameserver.data.xml.SkillTreeData;
import org.l2jmobius.gameserver.entity.actor.Npc;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.actor.enums.player.PlayerClass;
import org.l2jmobius.gameserver.entity.actor.holders.player.AutoUseSettingsHolder;
import org.l2jmobius.gameserver.entity.actor.holders.player.Shortcut;
import org.l2jmobius.gameserver.entity.actor.holders.player.SubClassHolder;
import org.l2jmobius.gameserver.entity.item.enums.ItemProcessType;
import org.l2jmobius.gameserver.entity.item.holders.ItemHolder;
import org.l2jmobius.gameserver.entity.item.instance.Item;
import org.l2jmobius.gameserver.mechanics.script.Script;
import org.l2jmobius.gameserver.mechanics.skill.Skill;
import org.l2jmobius.gameserver.mechanics.skill.holders.SkillLearn;
import org.l2jmobius.gameserver.network.serverpackets.NpcHtmlMessage;
import org.l2jmobius.gameserver.taskmanagers.AutoUseTaskManager;

/**
 * Shared part of the Red Libra NPCs that change a class for a Stone of Destiny.<br>
 * It lists the classes, offers to recover the Enhanced Rune Stones spent on skills and swaps the class.
 * @author Index, Gaikotsu, Notorion
 */
public abstract class FateChanger extends Script
{
	// Items
	private static final int EINHASAD_GOLDEN_COIN = 48472;
	private static final int ENHANCED_RUNE_STONE = 81453;
	private static final int ENHANCED_RUNE_STONE_BOUND = 82356; // Cannot be traded.
	
	// Skills
	private static final Set<Integer> KEPT_BUFFS = new HashSet<>();
	static
	{
		KEPT_BUFFS.add(32264); // Red's Elysium Blessing
		KEPT_BUFFS.add(32266); // Green's Elysium Vital Research
	}
	
	// Misc
	private static final long RECOVERY_FEE = 12000; // Einhasad's Golden Coins for each Enhanced Rune Stone.
	private static final int OVER_80_PERCENT_WEIGHT = 3;
	private static final int CHANGE = 1;
	private static final int CHANGE_WITH_RECOVERY = 2;
	
	private final List<String> _archetypes = new ArrayList<>();
	private final List<PlayerClass[]> _classes = new ArrayList<>();
	private final int _npcId;
	private final int _stoneId;
	
	/**
	 * Registers the NPC that changes the class.
	 * @param npcId The NPC id, its pages start with the same number.
	 * @param stoneId The item id of the Stone of Destiny the NPC takes.
	 */
	protected FateChanger(int npcId, int stoneId)
	{
		_npcId = npcId;
		_stoneId = stoneId;
		addStartNpc(npcId);
		addFirstTalkId(npcId);
		addTalkId(npcId);
	}
	
	/**
	 * Adds an archetype to the class list of the NPC.
	 * @param name The name shown on its button.
	 * @param classes The classes a player can pick from it.
	 */
	protected void addArchetype(String name, PlayerClass... classes)
	{
		_archetypes.add(name);
		_classes.add(classes);
	}
	
	/**
	 * Finds the page that tells a player why the NPC cannot change their class.
	 * @param player The player that talks to the NPC.
	 * @return The page suffix, {@code null} if the player can change their class.
	 */
	protected abstract String getBlockPage(Player player);
	
	/**
	 * Finishes the class change after the old skills are gone.
	 * @param player The player that changes class.
	 * @param newClass The class the player picked.
	 * @param runeStones The amount of Enhanced Rune Stones the player gets back.
	 */
	protected abstract void changeClass(Player player, PlayerClass newClass, int runeStones);
	
	/**
	 * Checks the conditions that both the main and the dual class change have.
	 * @param player The player that talks to the NPC.
	 * @return {@code true} if the player is transformed, has a summon or carries too much.
	 */
	protected boolean isUnfit(Player player)
	{
		return player.isTransformed() || player.hasSummon() || !player.isInventoryUnder80(false) || (player.getWeightPenalty() >= OVER_80_PERCENT_WEIGHT);
	}
	
	/**
	 * Checks whether a player has the Stone of Destiny the NPC takes.
	 * @param player The player that talks to the NPC.
	 * @return {@code true} if the player has the stone.
	 */
	protected boolean hasStone(Player player)
	{
		return hasQuestItems(player, _stoneId);
	}
	
	/**
	 * Loads a page of the NPC.
	 * @param player The player that talks to the NPC.
	 * @param suffix The part of the file name after the NPC id.
	 * @return The page with the name of the Stone of Destiny filled in.
	 */
	protected String getPage(Player player, String suffix)
	{
		return getHtm(player, _npcId + suffix + ".html").replace("%required_item%", "&#" + _stoneId + ";");
	}
	
	/**
	 * Shows the first page of the NPC.
	 * @param npc The NPC.
	 * @param player The player that talks to the NPC.
	 * @return The first page.
	 */
	@Override
	public String onFirstTalk(Npc npc, Player player)
	{
		return getPage(player, "");
	}
	
	/**
	 * Handles the dialog buttons.<br>
	 * The pages after the first two open only for a player that can change their class.
	 * @param event The name of the pressed button.
	 * @param npc The NPC.
	 * @param player The player that talks to the NPC.
	 * @return The page to show, {@code null} if the button is unknown.
	 */
	@Override
	public String onEvent(String event, Npc npc, Player player)
	{
		if (event.equals("back"))
		{
			return getPage(player, "");
		}
		
		if (event.equals("help"))
		{
			return getPage(player, "-9");
		}
		
		final String blockPage = getBlockPage(player);
		if (blockPage != null)
		{
			return getPage(player, blockPage);
		}
		
		final boolean isList = event.equals("list");
		final StringBuilder buttons = new StringBuilder();
		for (int index = 0; index < _archetypes.size(); index++)
		{
			final String archetypeEvent = "archetype_" + index;
			if (isList)
			{
				buttons.append("<button align=\"LEFT\" icon=\"NORMAL\" action=\"bypass -h Script ").append(getName()).append(' ').append(archetypeEvent).append("\">").append(_archetypes.get(index)).append("</button>");
				continue;
			}
			
			for (PlayerClass playerClass : _classes.get(index))
			{
				final int classId = playerClass.getId();
				final String classEvent = "class_" + classId;
				if (event.equals(classEvent))
				{
					return getConfirmPage(player, classId);
				}
				
				if (event.equals(archetypeEvent))
				{
					buttons.append("<button align=\"LEFT\" icon=\"NORMAL\" action=\"bypass -h Script ").append(getName()).append(' ').append(classEvent).append("\">").append(getClassName(classId)).append("</button>");
				}
			}
		}
		
		if (buttons.isEmpty())
		{
			return null;
		}
		
		return isList ? getPage(player, "-1").replace("%CLASS_NAMES%", buttons) : getPage(player, "-2").replace("%CLASS_LIST%", buttons);
	}
	
	/**
	 * Builds the last page before the class change.<br>
	 * A player with skills learned for Enhanced Rune Stones is asked whether to recover the stones.
	 * @param player The player that changes class.
	 * @param classId The id of the class the player picked.
	 * @return The page to show.
	 */
	private String getConfirmPage(Player player, int classId)
	{
		final List<String> skillNames = new ArrayList<>();
		final int runeStones = countRuneStones(player, skillNames);
		if (runeStones == 0)
		{
			return getPage(player, "-3").replace("%CONFIRM_BUTTON%", getConfirmButton(CHANGE, classId, "Select " + getClassName(classId)));
		}
		
		final long fee = runeStones * RECOVERY_FEE;
		String page = getPage(player, "-rune-nocoins");
		if (player.getInventory().getInventoryItemCount(EINHASAD_GOLDEN_COIN, -1) >= fee)
		{
			page = getPage(player, "-rune").replace("%RECOVER_BUTTON%", getConfirmButton(CHANGE_WITH_RECOVERY, classId, "Change with Enhanced Rune Stones recovery"));
		}
		
		return page.replace("%RUNE_SKILLS%", String.join("<br1>", skillNames)).replace("%FEE%", String.valueOf(fee)).replace("%NO_RECOVER_BUTTON%", getConfirmButton(CHANGE, classId, "Change without Enhanced Rune Stones recovery"));
	}
	
	/**
	 * Builds a button that starts the class change.
	 * @param ask The kind of class change.
	 * @param classId The id of the class the player picked.
	 * @param text The text of the button.
	 * @return The button.
	 */
	private static String getConfirmButton(int ask, int classId, String text)
	{
		return "<button align=\"LEFT\" icon=\"NORMAL\" action=\"bypass -h menu_select?ask=" + ask + "&reply=" + classId + "\">" + text + "</button>";
	}
	
	/**
	 * Finds the name of a class.
	 * @param classId The class id.
	 * @return The class name.
	 */
	private static String getClassName(int classId)
	{
		return ClassListData.getInstance().getClass(classId).getClassName();
	}
	
	/**
	 * Finds a class the NPC offers.
	 * @param classId The id of the class the player picked.
	 * @return The class, {@code null} if the NPC does not offer it.
	 */
	private PlayerClass getOfferedClass(int classId)
	{
		for (PlayerClass[] classes : _classes)
		{
			for (PlayerClass playerClass : classes)
			{
				if (playerClass.getId() == classId)
				{
					return playerClass;
				}
			}
		}
		
		return null;
	}
	
	/**
	 * Checks everything again and changes the class.<br>
	 * One change runs at a time, so a second request finds the class already changed.
	 * @param player The player that changes class.
	 * @param ask The kind of class change.
	 * @param classId The id of the class the player picked.
	 */
	protected synchronized void selectClass(Player player, int ask, int classId)
	{
		final PlayerClass newClass = getOfferedClass(classId);
		if ((newClass == null) || !player.isOnline() || ((ask != CHANGE) && (ask != CHANGE_WITH_RECOVERY)))
		{
			return;
		}
		
		String blockPage = getBlockPage(player);
		final SubClassHolder dualClass = player.getDualClass();
		if ((blockPage == null) && ((player.getBaseClass() == classId) || ((dualClass != null) && (dualClass.getId() == classId))))
		{
			blockPage = "-6";
		}
		
		if (blockPage != null)
		{
			player.sendPacket(new NpcHtmlMessage(getPage(player, blockPage)));
			return;
		}
		
		// The fee is paid before the Stone of Destiny is taken.
		int runeStones = 0;
		if (ask == CHANGE_WITH_RECOVERY)
		{
			runeStones = countRuneStones(player, new ArrayList<>());
			if ((runeStones > 0) && !player.destroyItemByItemId(ItemProcessType.FEE, EINHASAD_GOLDEN_COIN, runeStones * RECOVERY_FEE, player, true))
			{
				player.sendPacket(new NpcHtmlMessage(getConfirmPage(player, classId)));
				return;
			}
		}
		
		if (!takeItems(player, _stoneId, 1))
		{
			return;
		}
		
		player.abortCast();
		player.getCubicList().stopAll();
		player.getEffectList().stopAllToggles();
		stopBuffs(player); // Also ends the skills that replace other skills.
		stopAutoUse(player);
		
		final Set<Integer> classSkillIds = new HashSet<>();
		for (SkillLearn learn : getClassSkills(player).values())
		{
			classSkillIds.add(learn.getSkillId());
		}
		
		for (Skill skill : player.getAllSkills())
		{
			final int skillId = skill.getId();
			if (classSkillIds.contains(skillId) && !PlayerConfig.ERATON_RETAINED_SKILLS.contains(skillId))
			{
				player.removeSkill(skill);
			}
		}
		
		stopBuffs(player); // After removal of skills.
		changeClass(player, newClass, runeStones);
	}
	
	/**
	 * Finds the skills the active class of a player can learn.
	 * @param player The player.
	 * @return The skills by skill hash code.
	 */
	private static Map<Long, SkillLearn> getClassSkills(Player player)
	{
		return SkillTreeData.getInstance().getCompleteClassSkillTree(player.getPlayerClass());
	}
	
	/**
	 * Counts the Enhanced Rune Stones a player spent on the skills of the active class.
	 * @param player The player.
	 * @param skillNames The list that gets the names of those skills.
	 * @return The amount of Enhanced Rune Stones.
	 */
	private static int countRuneStones(Player player, List<String> skillNames)
	{
		final Map<Long, SkillLearn> classSkills = getClassSkills(player);
		int total = 0;
		for (Skill skill : player.getAllSkills())
		{
			final int skillLevel = skill.getLevel();
			int runeStones = 0;
			for (int level = 1; level <= skillLevel; level++)
			{
				final SkillLearn learn = classSkills.get(SkillData.getSkillHashCode(skill.getId(), level));
				if (learn != null)
				{
					runeStones += countRuneStones(learn);
				}
			}
			
			if (runeStones > 0)
			{
				total += runeStones;
				skillNames.add(skill.getName() + " Lv. " + skillLevel);
			}
		}
		
		return total;
	}
	
	/**
	 * Counts the Enhanced Rune Stones a skill level costs.<br>
	 * Items of the same group replace each other, so a group counts once.
	 * @param learn The skill level.
	 * @return The amount of Enhanced Rune Stones.
	 */
	private static int countRuneStones(SkillLearn learn)
	{
		int runeStones = 0;
		for (List<ItemHolder> group : learn.getRequiredItems())
		{
			for (ItemHolder item : group)
			{
				if (item.getId() == ENHANCED_RUNE_STONE)
				{
					runeStones += (int) item.getCount();
					break;
				}
			}
		}
		
		return runeStones;
	}
	
	/**
	 * Gives the recovered Enhanced Rune Stones.
	 * @param player The player that changed class.
	 * @param runeStones The amount of Enhanced Rune Stones.
	 */
	protected void giveRuneStones(Player player, int runeStones)
	{
		if (runeStones > 0)
		{
			giveItems(player, ENHANCED_RUNE_STONE_BOUND, runeStones);
		}
	}
	
	/**
	 * Stops the buffs of a player, except for the Red Libra buffs.
	 * @param player The player that changes class.
	 */
	private static void stopBuffs(Player player)
	{
		player.getEffectList().stopEffects(info -> !KEPT_BUFFS.contains(info.getSkill().getId()), false, false);
	}
	
	/**
	 * Removes the skills that do not belong to the new class and adds the ones it starts with.
	 * @param player The player that changed class.
	 */
	protected void refreshSkills(Player player)
	{
		SkillTreeData.getInstance().cleanSkillUponChangeClass(player);
		player.rewardSkills(); // The cleaning also removes common skills.
		
		final List<Integer> removedSkillIds = PlayerConfig.HARDIN_REMOVED_SKILLS.get(player.getPlayerClass().getId());
		if (removedSkillIds != null)
		{
			for (Integer skillId : removedSkillIds)
			{
				final Skill skill = player.getKnownSkill(skillId);
				if (skill != null)
				{
					player.removeSkill(skill);
				}
			}
		}
		
		player.disarmUnusableEquipment();
		player.restoreDualSkills();
	}
	
	/**
	 * Stops the automatic use of the skills and items on the shortcut bar.
	 * @param player The player that changes class.
	 */
	private static void stopAutoUse(Player player)
	{
		final AutoUseSettingsHolder settings = player.getAutoUseSettings();
		final AutoUseTaskManager autoUse = AutoUseTaskManager.getInstance();
		for (Shortcut shortcut : player.getAllShortcuts())
		{
			if (!shortcut.isAutoUse())
			{
				continue;
			}
			
			final int id = shortcut.getId();
			player.removeAutoShortcut(shortcut.getSlot(), shortcut.getPage());
			if (settings.isAutoSkill(id))
			{
				autoUse.removeAutoSkill(player, id);
				autoUse.removeAutoBuff(player, id);
				continue;
			}
			
			final Item item = player.getInventory().getItemByObjectId(id);
			if (item == null)
			{
				continue;
			}
			
			if (item.isPotion())
			{
				autoUse.removeAutoPotionItem(player);
			}
			else
			{
				autoUse.removeAutoSupplyItem(player, item.getId());
			}
		}
	}
}
