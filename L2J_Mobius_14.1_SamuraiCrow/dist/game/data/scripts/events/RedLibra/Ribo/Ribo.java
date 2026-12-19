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
package events.RedLibra.Ribo;

import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.actor.enums.player.PlayerClass;
import org.l2jmobius.gameserver.entity.actor.enums.player.SubclassInfoType;
import org.l2jmobius.gameserver.mechanics.events.EventType;
import org.l2jmobius.gameserver.mechanics.events.ListenerRegisterType;
import org.l2jmobius.gameserver.mechanics.events.annotations.Id;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterEvent;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterType;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.npc.OnNpcMenuSelect;
import org.l2jmobius.gameserver.network.serverpackets.ExSubjobInfo;
import org.l2jmobius.gameserver.network.serverpackets.ExUserInfoInvenWeight;
import org.l2jmobius.gameserver.network.serverpackets.SocialAction;

import events.RedLibra.FateChanger;

/**
 * Ribo in the Giran Temple changes the dual class for a Stone of Destiny - Dual Class.<br>
 * The player stays online.
 * @author Notorion
 */
public class Ribo extends FateChanger
{
	// NPC
	private static final int RIBO = 34804;
	
	// Items
	private static final int STONE_OF_DESTINY_DUAL_CLASS = 83604;
	private static final int CHAOS_POMANDER_DUAL_CLASS = 37375;
	
	// Misc
	private static final int MIN_LEVEL = 85;
	
	private Ribo()
	{
		super(RIBO, STONE_OF_DESTINY_DUAL_CLASS);
		addArchetype("Sigel Knight", PlayerClass.SIGEL_PHOENIX_KNIGHT, PlayerClass.SIGEL_HELL_KNIGHT, PlayerClass.SIGEL_EVA_TEMPLAR, PlayerClass.SIGEL_SHILLIEN_TEMPLAR);
		addArchetype("Tyrr Warrior", PlayerClass.TYRR_DUELIST, PlayerClass.TYRR_DREADNOUGHT, PlayerClass.TYRR_TITAN, PlayerClass.TYRR_GRAND_KHAVATARI, PlayerClass.TYRR_DOOMBRINGER);
		addArchetype("Othell Rogue", PlayerClass.OTHELL_ADVENTURER, PlayerClass.OTHELL_WIND_RIDER, PlayerClass.OTHELL_GHOST_HUNTER, PlayerClass.OTHELL_FORTUNE_SEEKER);
		addArchetype("Yul Archer", PlayerClass.YUL_SAGITTARIUS, PlayerClass.YUL_MOONLIGHT_SENTINEL, PlayerClass.YUL_GHOST_SENTINEL, PlayerClass.YUL_TRICKSTER);
		addArchetype("Feoh Wizard", PlayerClass.FEOH_ARCHMAGE, PlayerClass.FEOH_SOULTAKER, PlayerClass.FEOH_MYSTIC_MUSE, PlayerClass.FEOH_STORM_SCREAMER, PlayerClass.FEOH_SOUL_HOUND);
		addArchetype("Iss Enchanter", PlayerClass.ISS_HIEROPHANT, PlayerClass.ISS_SWORD_MUSE, PlayerClass.ISS_SPECTRAL_DANCER, PlayerClass.ISS_DOOMCRYER);
		addArchetype("Wynn Summoner", PlayerClass.WYNN_ARCANA_LORD, PlayerClass.WYNN_ELEMENTAL_MASTER, PlayerClass.WYNN_SPECTRAL_MASTER);
		addArchetype("Aeore Healer", PlayerClass.AEORE_CARDINAL, PlayerClass.AEORE_EVA_SAINT, PlayerClass.AEORE_SHILLIEN_SAINT);
	}
	
	/**
	 * Finds the page that tells a player why Ribo cannot change their dual class.
	 * @param player The player that talks to Ribo.
	 * @return The page suffix, {@code null} if the player can change their dual class.
	 */
	@Override
	protected String getBlockPage(Player player)
	{
		if (!player.isDualClassActive())
		{
			return "-8";
		}
		
		if (!player.isAwakenedClass() || (player.getLevel() < MIN_LEVEL) || (player.getBaseClass() == PlayerClass.SAMURAI.getId()))
		{
			return "-7";
		}
		
		if (isUnfit(player))
		{
			return "-5";
		}
		
		return hasStone(player) ? null : "-4";
	}
	
	/**
	 * Puts the new class in the dual class slot and refreshes the client.
	 * @param player The player that changes class.
	 * @param newClass The class the player picked.
	 * @param runeStones The amount of Enhanced Rune Stones the player gets back.
	 */
	@Override
	protected void changeClass(Player player, PlayerClass newClass, int runeStones)
	{
		player.setPlayerClass(newClass.getId());
		player.setAbilityPointsUsed(0, true);
		player.setHonorPointsUsed(0, true);
		player.restoreAbilitySkills();
		refreshSkills(player);
		player.regiveTemporarySkills(); // Noblesse, clan, castle and fort skills.
		takeItems(player, CHAOS_POMANDER_DUAL_CLASS, -1);
		giveItems(player, CHAOS_POMANDER_DUAL_CLASS, 2);
		giveRuneStones(player, runeStones);
		player.store(false);
		player.broadcastUserInfo();
		player.sendSkillList();
		player.sendPacket(new ExSubjobInfo(player, SubclassInfoType.CLASS_CHANGED));
		player.sendPacket(new ExUserInfoInvenWeight(player));
		player.broadcastPacket(new SocialAction(player.getObjectId(), 20));
	}
	
	/**
	 * Handles the button of the confirmation page.
	 * @param event The {@code OnNpcMenuSelect} event.
	 */
	@RegisterEvent(EventType.ON_NPC_MENU_SELECT)
	@RegisterType(ListenerRegisterType.NPC)
	@Id(RIBO)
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
		new Ribo();
	}
}
