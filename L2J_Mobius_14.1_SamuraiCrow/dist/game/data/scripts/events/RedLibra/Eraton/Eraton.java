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
package events.RedLibra.Eraton;

import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.actor.appearance.PlayerAppearance;
import org.l2jmobius.gameserver.entity.actor.enums.player.PlayerClass;
import org.l2jmobius.gameserver.entity.actor.enums.player.SubclassInfoType;
import org.l2jmobius.gameserver.entity.item.enums.ItemProcessType;
import org.l2jmobius.gameserver.entity.itemcontainer.ItemContainer;
import org.l2jmobius.gameserver.mechanics.events.EventType;
import org.l2jmobius.gameserver.mechanics.events.ListenerRegisterType;
import org.l2jmobius.gameserver.mechanics.events.annotations.Id;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterEvent;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterType;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.npc.OnNpcMenuSelect;
import org.l2jmobius.gameserver.mechanics.olympiad.Hero;
import org.l2jmobius.gameserver.mechanics.olympiad.Olympiad;
import org.l2jmobius.gameserver.mechanics.variables.PlayerVariables;
import org.l2jmobius.gameserver.network.Disconnection;
import org.l2jmobius.gameserver.network.serverpackets.ExSubjobInfo;
import org.l2jmobius.gameserver.network.serverpackets.ExUserInfoInvenWeight;
import org.l2jmobius.gameserver.network.serverpackets.LeaveWorld;
import org.l2jmobius.gameserver.network.serverpackets.SocialAction;

import events.RedLibra.FateChanger;

/**
 * Eraton in the Aden Temple changes the main class for a Stone of Destiny.<br>
 * The player is disconnected, the new class is loaded with the next login.
 * @author Index, Gaikotsu
 */
public class Eraton extends FateChanger
{
	// NPC
	private static final int ERATON = 34584;
	
	// Items
	private static final int STONE_OF_DESTINY = 17722;
	private static final int CHAOS_POMANDER = 37374;
	
	// Misc
	private static final int MIN_LEVEL = 85;
	
	private Eraton()
	{
		super(ERATON, STONE_OF_DESTINY);
		addArchetype("Sigel Knight", PlayerClass.SIGEL_PHOENIX_KNIGHT, PlayerClass.SIGEL_HELL_KNIGHT, PlayerClass.SIGEL_EVA_TEMPLAR, PlayerClass.SIGEL_SHILLIEN_TEMPLAR, PlayerClass.SIGEL_DEATH_KNIGHT);
		addArchetype("Tyrr Warrior", PlayerClass.TYRR_DUELIST, PlayerClass.TYRR_DREADNOUGHT, PlayerClass.TYRR_TITAN, PlayerClass.TYRR_GRAND_KHAVATARI, PlayerClass.TYRR_DOOMBRINGER, PlayerClass.TYRR_MAESTRO, PlayerClass.EVISCERATOR);
		addArchetype("Othell Rogue", PlayerClass.OTHELL_ADVENTURER, PlayerClass.OTHELL_WIND_RIDER, PlayerClass.OTHELL_GHOST_HUNTER, PlayerClass.OTHELL_FORTUNE_SEEKER);
		addArchetype("Yul Archer", PlayerClass.YUL_SAGITTARIUS, PlayerClass.YUL_MOONLIGHT_SENTINEL, PlayerClass.YUL_GHOST_SENTINEL, PlayerClass.YUL_TRICKSTER);
		addArchetype("Feoh Wizard", PlayerClass.FEOH_ARCHMAGE, PlayerClass.FEOH_SOULTAKER, PlayerClass.FEOH_MYSTIC_MUSE, PlayerClass.FEOH_STORM_SCREAMER, PlayerClass.FEOH_SOUL_HOUND, PlayerClass.SAYHA_SEER);
		addArchetype("Iss Enchanter", PlayerClass.ISS_HIEROPHANT, PlayerClass.ISS_SWORD_MUSE, PlayerClass.ISS_SPECTRAL_DANCER, PlayerClass.ISS_DOOMCRYER, PlayerClass.ISS_DOMINATOR);
		addArchetype("Wynn Summoner", PlayerClass.WYNN_ARCANA_LORD, PlayerClass.WYNN_ELEMENTAL_MASTER, PlayerClass.WYNN_SPECTRAL_MASTER);
		addArchetype("Aeore Healer", PlayerClass.AEORE_CARDINAL, PlayerClass.AEORE_EVA_SAINT, PlayerClass.AEORE_SHILLIEN_SAINT);
		addArchetype("Shine Maker", PlayerClass.SHINE_MAKER);
		addArchetype("Warg", PlayerClass.WARG_4);
		addArchetype("Samurai", PlayerClass.SAMURAI);
	}
	
	/**
	 * Finds the page that tells a player why Eraton cannot change their main class.
	 * @param player The player that talks to Eraton.
	 * @return The page suffix, {@code null} if the player can change their main class.
	 */
	@Override
	protected String getBlockPage(Player player)
	{
		if (!player.isAwakenedClass() || (player.getLevel() < MIN_LEVEL))
		{
			return "-7";
		}
		
		if (isUnfit(player) || player.isSubClassActive())
		{
			return "-5";
		}
		
		if (player.isHero() || player.isTrueHero() || Hero.getInstance().isUnclaimedHero(player.getObjectId()))
		{
			return "-8";
		}
		
		return hasStone(player) ? null : "-4";
	}
	
	/**
	 * Replaces the main class and disconnects the player.
	 * @param player The player that changes class.
	 * @param newClass The class the player picked.
	 * @param runeStones The amount of Enhanced Rune Stones the player gets back.
	 */
	@Override
	protected void changeClass(Player player, PlayerClass newClass, int runeStones)
	{
		setOriginalClass(player, newClass);
		resetLooks(player);
		player.setPlayerClass(newClass.getId());
		player.setBaseClass(player.getActiveClass());
		player.setAbilityPointsUsed(0, true);
		player.setHonorPointsUsed(0, true);
		player.restoreAbilitySkills();
		player.storeMe();
		refreshSkills(player);
		
		final ItemContainer warehouse = player.getWarehouse();
		final long storedPomanders = warehouse.getInventoryItemCount(CHAOS_POMANDER, -1);
		if (storedPomanders > 0)
		{
			warehouse.destroyItemByItemId(ItemProcessType.FEE, CHAOS_POMANDER, storedPomanders, player, null);
		}
		
		takeItems(player, CHAOS_POMANDER, -1);
		giveItems(player, CHAOS_POMANDER, 2);
		giveRuneStones(player, runeStones);
		
		// TODO: SET 1000 points for Olympiad after change main class.
		final int playerId = player.getObjectId();
		Olympiad.removeNobleStats(playerId);
		
		player.store(false);
		player.broadcastUserInfo();
		player.sendSkillList();
		player.sendPacket(new ExSubjobInfo(player, SubclassInfoType.CLASS_CHANGED));
		player.sendPacket(new ExUserInfoInvenWeight(player));
		player.sendPacket(new SocialAction(playerId, 20));
		Disconnection.of(player).storeAndDeleteWith(LeaveWorld.STATIC_PACKET);
	}
	
	/**
	 * Sets the class that decides the race and the looks of the player.<br>
	 * Only the special classes change them, any other class keeps the race of the player.
	 * @param player The player that changes class.
	 * @param newClass The class the player picked.
	 */
	private static void setOriginalClass(Player player, PlayerClass newClass)
	{
		final PlayerAppearance appearance = player.getAppearance();
		switch (newClass)
		{
			case SIGEL_DEATH_KNIGHT:
			case WARG_4:
			case SAMURAI:
			{
				appearance.setMale();
				player.setOriginalClass(newClass);
				break;
			}
			case EVISCERATOR:
			case SAYHA_SEER:
			case SHINE_MAKER:
			{
				appearance.setFemale();
				player.setOriginalClass(newClass);
				break;
			}
			case TYRR_MAESTRO:
			case ISS_DOMINATOR:
			{
				player.setOriginalClass(newClass);
				break;
			}
			default:
			{
				keepRace(player);
				break;
			}
		}
		
		player.setDeathKnight(newClass == PlayerClass.SIGEL_DEATH_KNIGHT);
		player.setWarg(newClass == PlayerClass.WARG_4);
		player.setSamurai(newClass == PlayerClass.SAMURAI);
	}
	
	/**
	 * Sets the default face and hair and drops the ones of the Beauty Shop.
	 * @param player The player that changes class.
	 */
	private static void resetLooks(Player player)
	{
		final PlayerAppearance appearance = player.getAppearance();
		appearance.setFace(0);
		appearance.setHairColor(0);
		appearance.setHairStyle(0);
		
		final PlayerVariables variables = player.getVariables();
		variables.remove("visualHairId");
		variables.remove("visualHairColorId");
		variables.remove("visualFaceId");
	}
	
	/**
	 * Keeps the race of a player that picks a class without its own looks.<br>
	 * A special class leaves its looks behind for a common class of the same race.
	 * @param player The player that changes class.
	 */
	private static void keepRace(Player player)
	{
		final PlayerClass oldClass = player.getPlayerClass();
		if ((oldClass == PlayerClass.SIGEL_DEATH_KNIGHT) || (oldClass == PlayerClass.WARG_4))
		{
			player.setOriginalClass(PlayerClass.SIGEL_PHOENIX_KNIGHT);
		}
		else if (oldClass == PlayerClass.SHINE_MAKER)
		{
			player.setOriginalClass(PlayerClass.MAESTRO);
		}
		else if (oldClass == PlayerClass.SAMURAI)
		{
			player.setOriginalClass(PlayerClass.TYRR_DOOMBRINGER);
		}
		else if (player.getOriginalClass() == null)
		{
			player.setOriginalClass(oldClass);
		}
	}
	
	/**
	 * Handles the button of the confirmation page.
	 * @param event The {@code OnNpcMenuSelect} event.
	 */
	@RegisterEvent(EventType.ON_NPC_MENU_SELECT)
	@RegisterType(ListenerRegisterType.NPC)
	@Id(ERATON)
	public void onNpcMenuSelect(OnNpcMenuSelect event)
	{
		selectClass(event.getTalker(), event.getAsk(), event.getReply());
	}
	
	/**
	 * Loads the script.
	 * @param args The command line arguments, unused.
	 */
	public static void main(String[] args)
	{
		new Eraton();
	}
}
