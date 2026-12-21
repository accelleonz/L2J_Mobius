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
package org.l2jmobius.gameserver.mechanics.stats;

import java.util.ArrayList;
import java.util.List;

import org.l2jmobius.commons.util.Rnd;
import org.l2jmobius.gameserver.config.GeneralConfig;
import org.l2jmobius.gameserver.config.NpcConfig;
import org.l2jmobius.gameserver.config.PlayerConfig;
import org.l2jmobius.gameserver.config.RatesConfig;
import org.l2jmobius.gameserver.config.custom.ChampionMonstersConfig;
import org.l2jmobius.gameserver.config.custom.ClassBalanceConfig;
import org.l2jmobius.gameserver.data.sql.ClanHallTable;
import org.l2jmobius.gameserver.data.xml.HitConditionBonusData;
import org.l2jmobius.gameserver.data.xml.KarmaLossData;
import org.l2jmobius.gameserver.entity.actor.Creature;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.actor.enums.creature.Position;
import org.l2jmobius.gameserver.entity.actor.holders.creature.EffectList;
import org.l2jmobius.gameserver.entity.actor.instance.Cubic;
import org.l2jmobius.gameserver.entity.actor.instance.SiegeFlag;
import org.l2jmobius.gameserver.entity.actor.instance.StaticObject;
import org.l2jmobius.gameserver.entity.actor.transform.Transform;
import org.l2jmobius.gameserver.entity.clan.Clan;
import org.l2jmobius.gameserver.entity.item.Armor;
import org.l2jmobius.gameserver.entity.item.ItemTemplate;
import org.l2jmobius.gameserver.entity.item.Weapon;
import org.l2jmobius.gameserver.entity.item.enums.ShotType;
import org.l2jmobius.gameserver.entity.item.type.ArmorType;
import org.l2jmobius.gameserver.entity.item.type.WeaponType;
import org.l2jmobius.gameserver.entity.residences.ClanHall;
import org.l2jmobius.gameserver.entity.zone.ZoneId;
import org.l2jmobius.gameserver.entity.zone.type.CastleZone;
import org.l2jmobius.gameserver.entity.zone.type.ClanHallZone;
import org.l2jmobius.gameserver.entity.zone.type.FortZone;
import org.l2jmobius.gameserver.entity.zone.type.MotherTreeZone;
import org.l2jmobius.gameserver.managers.CastleManager;
import org.l2jmobius.gameserver.managers.FortManager;
import org.l2jmobius.gameserver.managers.SiegeManager;
import org.l2jmobius.gameserver.managers.ZoneManager;
import org.l2jmobius.gameserver.mechanics.effects.EffectType;
import org.l2jmobius.gameserver.mechanics.sevensigns.SevenSigns;
import org.l2jmobius.gameserver.mechanics.sevensigns.SevenSignsFestival;
import org.l2jmobius.gameserver.mechanics.siege.Castle;
import org.l2jmobius.gameserver.mechanics.siege.Fort;
import org.l2jmobius.gameserver.mechanics.siege.Siege;
import org.l2jmobius.gameserver.mechanics.siege.SiegeClan;
import org.l2jmobius.gameserver.mechanics.skill.BuffInfo;
import org.l2jmobius.gameserver.mechanics.skill.Skill;
import org.l2jmobius.gameserver.mechanics.skill.enums.DispelSlotType;
import org.l2jmobius.gameserver.network.SystemMessageId;
import org.l2jmobius.gameserver.network.serverpackets.SystemMessage;
import org.l2jmobius.gameserver.util.LocationUtil;
import org.l2jmobius.gameserver.util.MathUtil;

/**
 * This class provides global calculation logic for various game mechanics.<br>
 * It contains utility methods used to determine stats, damage, and other numerical values across the server.
 */
public class Formulas
{
	/** Regeneration Task period. */
	private static final int HP_REGENERATE_PERIOD = 3000; // 3 secs
	
	public static final byte SHIELD_DEFENSE_FAILED = 0; // no shield defense
	public static final byte SHIELD_DEFENSE_SUCCEED = 1; // normal shield defense
	public static final byte SHIELD_DEFENSE_PERFECT_BLOCK = 2; // perfect block
	
	private static final byte MELEE_ATTACK_RANGE = 40;
	
	/**
	 * Retrieves the health regeneration period for a specific {@code Creature}.<br>
	 * This method returns a modified value if the creature is a door.
	 * @param creature The {@code Creature} to check.
	 * @return The regeneration period as an {@code int}.
	 */
	public static int getRegeneratePeriod(Creature creature)
	{
		return creature.isDoor() ? HP_REGENERATE_PERIOD * 100 : HP_REGENERATE_PERIOD;
	}
	
	/**
	 * Calculates the health regeneration rate for a given {@code Creature}.<br>
	 * This method accounts for base stats, multipliers, and various environmental bonuses.<br>
	 * It handles specific logic for players, pets, and champion monsters.
	 * @param creature The {@code Creature} to calculate the regeneration for.
	 * @return The final calculated health regeneration rate as a {@code double}.
	 */
	public static double calcHpRegen(Creature creature)
	{
		double init = creature.isPlayer() ? creature.asPlayer().getTemplate().getBaseHpRegen(creature.getLevel()) : creature.getTemplate().getBaseHpReg();
		double hpRegenMultiplier = creature.isRaid() ? NpcConfig.RAID_HP_REGEN_MULTIPLIER : PlayerConfig.HP_REGEN_MULTIPLIER;
		double hpRegenBonus = 0;
		
		if (ChampionMonstersConfig.CHAMPION_ENABLE && creature.isChampion())
		{
			hpRegenMultiplier *= ChampionMonstersConfig.CHAMPION_HP_REGEN;
		}
		
		if (creature.isPlayer())
		{
			final Player player = creature.asPlayer();
			
			// SevenSigns Festival modifier
			if (SevenSignsFestival.getInstance().isFestivalInProgress() && player.isFestivalParticipant())
			{
				hpRegenMultiplier *= calcFestivalRegenModifier(player);
			}
			else
			{
				final double siegeModifier = calcSiegeRegenModifier(player);
				if (siegeModifier > 0)
				{
					hpRegenMultiplier *= siegeModifier;
				}
			}
			
			final Clan clan = player.getClan();
			if (player.isInsideZone(ZoneId.CLAN_HALL) && (clan != null) && (clan.getHideoutId() > 0))
			{
				final ClanHallZone zone = ZoneManager.getInstance().getZone(player, ClanHallZone.class);
				final int posChIndex = zone == null ? -1 : zone.getResidenceId();
				final int clanHallIndex = clan.getHideoutId();
				if ((clanHallIndex > 0) && (clanHallIndex == posChIndex))
				{
					final ClanHall clansHall = ClanHallTable.getInstance().getClanHallById(clanHallIndex);
					if ((clansHall != null) && (clansHall.getFunction(ClanHall.FUNC_RESTORE_HP) != null))
					{
						hpRegenMultiplier *= 1 + ((double) clansHall.getFunction(ClanHall.FUNC_RESTORE_HP).getLevel() / 100);
					}
				}
			}
			
			if (player.isInsideZone(ZoneId.CASTLE) && (clan != null) && (clan.getCastleId() > 0))
			{
				final CastleZone zone = ZoneManager.getInstance().getZone(player, CastleZone.class);
				final int posCastleIndex = zone == null ? -1 : zone.getResidenceId();
				final int castleIndex = clan.getCastleId();
				if ((castleIndex > 0) && (castleIndex == posCastleIndex))
				{
					final Castle castle = CastleManager.getInstance().getCastleById(castleIndex);
					if ((castle != null) && (castle.getFunction(Castle.FUNC_RESTORE_HP) != null))
					{
						hpRegenMultiplier *= 1 + ((double) castle.getFunction(Castle.FUNC_RESTORE_HP).getLvl() / 100);
					}
				}
			}
			
			if (player.isInsideZone(ZoneId.FORT) && (clan != null) && (clan.getFortId() > 0))
			{
				final FortZone zone = ZoneManager.getInstance().getZone(player, FortZone.class);
				final int posFortIndex = zone == null ? -1 : zone.getResidenceId();
				final int fortIndex = clan.getFortId();
				if ((fortIndex > 0) && (fortIndex == posFortIndex))
				{
					final Fort fort = FortManager.getInstance().getFortById(fortIndex);
					if ((fort != null) && (fort.getFunction(Fort.FUNC_RESTORE_HP) != null))
					{
						hpRegenMultiplier *= 1 + ((double) fort.getFunction(Fort.FUNC_RESTORE_HP).getLevel() / 100);
					}
				}
			}
			
			// Mother Tree effect is calculated at last.
			if (player.isInsideZone(ZoneId.MOTHER_TREE))
			{
				final MotherTreeZone zone = ZoneManager.getInstance().getZone(player, MotherTreeZone.class);
				final int hpBonus = zone == null ? 0 : zone.getHpRegenBonus();
				hpRegenBonus += hpBonus;
			}
			
			// Calculate Movement bonus
			if (player.isSitting())
			{
				hpRegenMultiplier *= 1.5; // Sitting
			}
			else if (!player.isMoving())
			{
				hpRegenMultiplier *= 1.1; // Staying
			}
			else if (player.isRunning())
			{
				hpRegenMultiplier *= 0.7; // Running
			}
			
			// Add CON bonus
			init *= creature.getLevelMod() * BaseStat.CON.calcBonus(creature);
		}
		else if (creature.isPet())
		{
			init = creature.asPet().getPetLevelData().getPetRegenHP() * NpcConfig.PET_HP_REGEN_MULTIPLIER;
		}
		
		return (creature.getStat().getValue(Stat.REGENERATE_HP_RATE, Math.max(1, init)) * hpRegenMultiplier) + hpRegenBonus;
	}
	
	/**
	 * Calculates the mana regeneration rate for a given {@code Creature}.<br>
	 * This method accounts for base stats, multipliers, and various environmental bonuses.<br>
	 * It handles specific logic for players, pets, and raid entities.
	 * @param creature The {@code Creature} to calculate the regeneration for.
	 * @return The final calculated mana regeneration rate as a {@code double}.
	 */
	public static double calcMpRegen(Creature creature)
	{
		double init = creature.isPlayer() ? creature.asPlayer().getTemplate().getBaseMpRegen(creature.getLevel()) : creature.getTemplate().getBaseMpReg();
		double mpRegenMultiplier = creature.isRaid() ? NpcConfig.RAID_MP_REGEN_MULTIPLIER : PlayerConfig.MP_REGEN_MULTIPLIER;
		double mpRegenBonus = 0;
		
		if (creature.isPlayer())
		{
			final Player player = creature.asPlayer();
			final double siegeModifier = calcSiegeRegenModifier(player);
			if (siegeModifier > 0)
			{
				mpRegenMultiplier *= siegeModifier;
			}
			
			// SevenSigns Festival modifier
			if (SevenSignsFestival.getInstance().isFestivalInProgress() && player.isFestivalParticipant())
			{
				mpRegenMultiplier *= calcFestivalRegenModifier(player);
			}
			
			// Mother Tree effect is calculated at last'
			if (player.isInsideZone(ZoneId.MOTHER_TREE))
			{
				final MotherTreeZone zone = ZoneManager.getInstance().getZone(player, MotherTreeZone.class);
				final int mpBonus = zone == null ? 0 : zone.getMpRegenBonus();
				mpRegenBonus += mpBonus;
			}
			
			final Clan clan = player.getClan();
			if (player.isInsideZone(ZoneId.CLAN_HALL) && (clan != null) && (clan.getHideoutId() > 0))
			{
				final ClanHallZone zone = ZoneManager.getInstance().getZone(player, ClanHallZone.class);
				final int posChIndex = zone == null ? -1 : zone.getResidenceId();
				final int clanHallIndex = clan.getHideoutId();
				if ((clanHallIndex > 0) && (clanHallIndex == posChIndex))
				{
					final ClanHall clansHall = ClanHallTable.getInstance().getClanHallById(clanHallIndex);
					if ((clansHall != null) && (clansHall.getFunction(ClanHall.FUNC_RESTORE_MP) != null))
					{
						mpRegenMultiplier *= 1 + ((double) clansHall.getFunction(ClanHall.FUNC_RESTORE_MP).getLevel() / 100);
					}
				}
			}
			
			if (player.isInsideZone(ZoneId.CASTLE) && (clan != null) && (clan.getCastleId() > 0))
			{
				final CastleZone zone = ZoneManager.getInstance().getZone(player, CastleZone.class);
				final int posCastleIndex = zone == null ? -1 : zone.getResidenceId();
				final int castleIndex = clan.getCastleId();
				if ((castleIndex > 0) && (castleIndex == posCastleIndex))
				{
					final Castle castle = CastleManager.getInstance().getCastleById(castleIndex);
					if ((castle != null) && (castle.getFunction(Castle.FUNC_RESTORE_MP) != null))
					{
						mpRegenMultiplier *= 1 + ((double) castle.getFunction(Castle.FUNC_RESTORE_MP).getLvl() / 100);
					}
				}
			}
			
			if (player.isInsideZone(ZoneId.FORT) && (clan != null) && (clan.getFortId() > 0))
			{
				final FortZone zone = ZoneManager.getInstance().getZone(player, FortZone.class);
				final int posFortIndex = zone == null ? -1 : zone.getResidenceId();
				final int fortIndex = clan.getFortId();
				if ((fortIndex > 0) && (fortIndex == posFortIndex))
				{
					final Fort fort = FortManager.getInstance().getFortById(fortIndex);
					if ((fort != null) && (fort.getFunction(Fort.FUNC_RESTORE_MP) != null))
					{
						mpRegenMultiplier *= 1 + ((double) fort.getFunction(Fort.FUNC_RESTORE_MP).getLevel() / 100);
					}
				}
			}
			
			// Calculate Movement bonus
			if (player.isSitting())
			{
				mpRegenMultiplier *= 1.5; // Sitting
			}
			else if (!player.isMoving())
			{
				mpRegenMultiplier *= 1.1; // Staying
			}
			else if (player.isRunning())
			{
				mpRegenMultiplier *= 0.7; // Running
			}
			
			// Add MEN bonus
			init *= creature.getLevelMod() * BaseStat.MEN.calcBonus(creature);
		}
		else if (creature.isPet())
		{
			init = creature.asPet().getPetLevelData().getPetRegenMP() * NpcConfig.PET_MP_REGEN_MULTIPLIER;
		}
		
		return (creature.getStat().getValue(Stat.REGENERATE_MP_RATE, Math.max(1, init)) * mpRegenMultiplier) + mpRegenBonus;
	}
	
	/**
	 * Calculates the current CP regeneration rate for a {@code Player}.<br>
	 * This value considers base stats, level modifiers, and CON bonuses.<br>
	 * It also applies multipliers based on whether the player is sitting, moving, or running.
	 * @param player The {@code Player} object to calculate the regeneration for.
	 * @return The final calculated CP regeneration rate as a {@code double}.
	 */
	public static double calcCpRegen(Player player)
	{
		// With CON bonus
		final double init = player.asPlayer().getTemplate().getBaseCpRegen(player.getLevel()) * player.getLevelMod() * BaseStat.CON.calcBonus(player);
		double cpRegenMultiplier = PlayerConfig.CP_REGEN_MULTIPLIER;
		if (player.isSitting())
		{
			cpRegenMultiplier *= 1.5; // Sitting
		}
		else if (!player.isMoving())
		{
			cpRegenMultiplier *= 1.1; // Staying
		}
		else if (player.isRunning())
		{
			cpRegenMultiplier *= 0.7; // Running
		}
		
		return player.getStat().getValue(Stat.REGENERATE_CP_RATE, Math.max(1, init)) * cpRegenMultiplier;
	}
	
	/**
	 * Calculates the regeneration modifier for a player during a festival.<br>
	 * This value decreases as the player moves further from the center of the arena.<br>
	 * If the player is not in a festival, it returns {@code 1.0}.
	 * @param player The {@code Player} to calculate the modifier for.
	 * @return The calculated regeneration modifier as a {@code double}.
	 */
	public static double calcFestivalRegenModifier(Player player)
	{
		final int[] festivalInfo = SevenSignsFestival.getInstance().getFestivalForPlayer(player);
		final int festivalId = festivalInfo[1];
		
		// If the player isn't found in the festival, leave the regen rate as it is.
		if (festivalId < 0)
		{
			return 1.0;
		}
		
		final int oracle = festivalInfo[0];
		int[] festivalCenter;
		
		// Retrieve the X and Y coords for the center of the festival arena the player is in.
		if (oracle == SevenSigns.CABAL_DAWN)
		{
			festivalCenter = SevenSignsFestival.FESTIVAL_DAWN_PLAYER_SPAWNS[festivalId];
		}
		else
		{
			festivalCenter = SevenSignsFestival.FESTIVAL_DUSK_PLAYER_SPAWNS[festivalId];
		}
		
		// Check the distance between the player and the player spawn point, in the center of the arena.
		final double distToCenter = player.calculateDistance2D(festivalCenter[0], festivalCenter[1], 0);
		
		return Math.max(0.35, 1.0 - (distToCenter * 0.0005)); // Maximum Decreased Regen of -65%.
	}
	
	/**
	 * Calculates the regeneration modifier for a player during a siege.<br>
	 * This method checks if the player is part of an active siege and near a flag.<br>
	 * It returns a multiplier based on these conditions.
	 * @param player The {@code Player} object to check.
	 * @return A {@code double} representing the regeneration modifier, or 0 if conditions are not met.
	 */
	public static double calcSiegeRegenModifier(Player player)
	{
		if (player == null)
		{
			return 0;
		}
		
		final Clan clan = player.getClan();
		if (clan == null)
		{
			return 0;
		}
		
		final Siege siege = SiegeManager.getInstance().getSiege(player.getX(), player.getY(), player.getZ());
		if ((siege == null) || !siege.isInProgress())
		{
			return 0;
		}
		
		final SiegeClan siegeClan = siege.getAttackerClan(clan.getId());
		if ((siegeClan == null) || siegeClan.getFlag().isEmpty() || !LocationUtil.checkIfInRange(200, player, siegeClan.getFlag().stream().findFirst().get(), true))
		{
			return 0;
		}
		
		return 1.5; // If all is true, then modifier will be 50% more.
	}
	
	/**
	 * Calculates the physical blow damage dealt by an attacker to a target.<br>
	 * This method accounts for defense, skill power, and proximity bonuses.<br>
	 * It also applies PvP/PvE multipliers and critical hit modifiers.<br>
	 * The final result is guaranteed to be at least 1.0.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} receiving the damage.
	 * @param skill The {@code Skill} being used for the attack.
	 * @param shld The shield defense status of the target.
	 * @param ss Whether the attacker is using a special strike.
	 * @return The calculated damage as a {@code double}.
	 */
	public static double calcBlowDamage(Creature attacker, Creature target, Skill skill, byte shld, boolean ss)
	{
		double defence = target.getPDef(attacker);
		
		switch (shld)
		{
			case SHIELD_DEFENSE_SUCCEED:
			{
				defence += target.getShldDef();
				break;
			}
			case SHIELD_DEFENSE_PERFECT_BLOCK: // perfect block
			{
				return 1;
			}
		}
		
		final boolean isPvP = attacker.isPlayable() && target.isPlayable();
		final boolean isPvE = attacker.isPlayable() && target.isAttackable();
		final double power = skill.getPower(isPvP, isPvE);
		double damage = 0;
		final double proximityBonus = attacker.isBehind(target) ? 1.2 : attacker.isInFrontOf(target) ? 1 : 1.1; // Behind: +20% - Side: +10% (TODO: values are unconfirmed, possibly custom, remove or update when confirmed);
		final double ssboost = ss ? 1.458 : 1;
		double pvpBonus = 1;
		
		if (isPvP)
		{
			// Damage bonuses in PvP fight
			pvpBonus = attacker.getStat().getValue(Stat.PVP_PHYS_SKILL_DMG, 1);
			pvpBonus *= ClassBalanceConfig.PVP_BLOW_SKILL_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
			
			// Defense bonuses in PvP fight
			defence *= target.getStat().getValue(Stat.PVP_PHYS_SKILL_DEF, 1);
			defence *= ClassBalanceConfig.PVP_BLOW_SKILL_DEFENCE_MULTIPLIERS[target.asPlayer().getPlayerClass().getId()];
		}
		
		if (isPvE)
		{
			pvpBonus *= ClassBalanceConfig.PVE_BLOW_SKILL_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
		}
		
		if (attacker.isAttackable() && target.isPlayable())
		{
			defence *= ClassBalanceConfig.PVE_BLOW_SKILL_DEFENCE_MULTIPLIERS[target.asPlayer().getPlayerClass().getId()];
		}
		
		// Initial damage
		final double baseMod = ((77 * (power + (attacker.getPAtk() * ssboost))) / defence);
		
		// Critical
		final double criticalMod = (attacker.getStat().getValue(Stat.CRITICAL_DAMAGE, 1));
		final double criticalModPos = (((attacker.getStat().getPositionTypeValue(Stat.CRITICAL_DAMAGE, Position.getPosition(attacker, target)) - 1) / 2) + 1);
		final double criticalVulnMod = (target.getStat().getValue(Stat.DEFENCE_CRITICAL_DAMAGE, 1));
		final double criticalAddMod = ((attacker.getStat().getValue(Stat.CRITICAL_DAMAGE_ADD, 0) * 6.1 * 77) / defence);
		final double criticalAddVuln = target.getStat().getValue(Stat.DEFENCE_CRITICAL_DAMAGE_ADD, 0);
		
		// Trait, elements
		final double weaponTraitMod = calcWeaponTraitBonus(attacker, target);
		final double generalTraitMod = calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false);
		final double attributeMod = calcAttributeBonus(attacker, target, skill);
		
		// Random weapon damage for physical skills (blow).
		final double weaponMod = PlayerConfig.RANDOMIZE_PHYSICAL_SKILL_DAMAGE ? attacker.getRandomDamageMultiplier() : 1.0;
		
		double penaltyMod = 1;
		if (target.isAttackable() && !target.isRaid() && !target.isRaidMinion() && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY))
		{
			final Player attackerPlayer = attacker.asPlayer();
			if ((attackerPlayer != null) && ((target.getLevel() - attackerPlayer.getLevel()) >= 2))
			{
				final int levelDiff = target.getLevel() - attackerPlayer.getLevel() - 1;
				if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length)
				{
					penaltyMod *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
				}
				else
				{
					penaltyMod *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
				}
			}
		}
		
		damage = (baseMod * criticalMod * criticalModPos * criticalVulnMod * proximityBonus * pvpBonus) + criticalAddMod + criticalAddVuln;
		damage *= weaponTraitMod;
		damage *= generalTraitMod;
		damage *= attributeMod;
		damage *= weaponMod;
		damage *= penaltyMod;
		
		return Math.max(damage, 1);
	}
	
	/**
	 * Calculates the damage dealt by a backstab attack.<br>
	 * This method accounts for proximity bonuses, PvP multipliers, and critical hits.<br>
	 * It also applies weapon randomization and attribute modifiers.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} receiving the damage.
	 * @param skill The {@code Skill} being used for the attack.
	 * @param shld The shield defense status of the target.
	 * @param ss A boolean indicating if a special strike is active.
	 * @return The final calculated damage as a {@code double}.
	 */
	public static double calcBackstabDamage(Creature attacker, Creature target, Skill skill, byte shld, boolean ss)
	{
		double defence = target.getPDef(attacker);
		
		switch (shld)
		{
			case SHIELD_DEFENSE_SUCCEED:
			{
				defence += target.getShldDef();
				break;
			}
			case SHIELD_DEFENSE_PERFECT_BLOCK: // perfect block
			{
				return 1;
			}
		}
		
		final boolean isPvP = attacker.isPlayable() && target.isPlayer();
		final boolean isPvE = attacker.isPlayable() && target.isAttackable();
		double damage = 0;
		final double proximityBonus = attacker.isBehind(target) ? 1.2 : attacker.isInFrontOf(target) ? 1 : 1.1; // Behind: +20% - Side: +10%
		final double ssboost = ss ? 1.458 : 1;
		double pvpBonus = 1;
		
		if (isPvP)
		{
			// Damage bonuses in PvP fight
			pvpBonus = attacker.getStat().getValue(Stat.PVP_PHYS_SKILL_DMG, 1);
			pvpBonus *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
			
			// Defense bonuses in PvP fight
			defence *= target.getStat().getValue(Stat.PVP_PHYS_SKILL_DEF, 1);
			defence *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DEFENCE_MULTIPLIERS[target.asPlayer().getPlayerClass().getId()];
		}
		
		// Initial damage
		final double baseMod = ((77 * (skill.getPower(isPvP, isPvE) + attacker.getPAtk())) / defence) * ssboost;
		
		// Critical
		final double criticalMod = (attacker.getStat().getValue(Stat.CRITICAL_DAMAGE, 1));
		final double criticalModPos = (((attacker.getStat().getPositionTypeValue(Stat.CRITICAL_DAMAGE, Position.getPosition(attacker, target)) - 1) / 2) + 1);
		final double criticalVulnMod = (target.getStat().getValue(Stat.DEFENCE_CRITICAL_DAMAGE, 1));
		final double criticalAddMod = ((attacker.getStat().getValue(Stat.CRITICAL_DAMAGE_ADD, 0) * 6.1 * 77) / defence);
		final double criticalAddVuln = target.getStat().getValue(Stat.DEFENCE_CRITICAL_DAMAGE_ADD, 0);
		
		// Trait, elements
		final double generalTraitMod = calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false);
		final double attributeMod = calcAttributeBonus(attacker, target, skill);
		
		// Random weapon damage for physical skills (backstab).
		final double weaponMod = PlayerConfig.RANDOMIZE_PHYSICAL_SKILL_DAMAGE ? attacker.getRandomDamageMultiplier() : 1.0;
		
		double penaltyMod = 1;
		if (target.isAttackable() && !target.isRaid() && !target.isRaidMinion() && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY))
		{
			final int targetLevel = target.getLevel();
			final Player attackerPlayer = attacker.asPlayer();
			if ((attackerPlayer != null) && ((targetLevel - attackerPlayer.getLevel()) >= 2))
			{
				final int levelDiff = targetLevel - attackerPlayer.getLevel() - 1;
				if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length)
				{
					penaltyMod *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
				}
				else
				{
					penaltyMod *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
				}
			}
		}
		
		damage = (baseMod * criticalMod * criticalModPos * criticalVulnMod * proximityBonus * pvpBonus) + criticalAddMod + criticalAddVuln;
		damage *= generalTraitMod;
		damage *= attributeMod;
		damage *= weaponMod;
		damage *= penaltyMod;
		
		return Math.max(damage, 1);
	}
	
	/**
	 * Calculates the final physical damage dealt by an attacker to a target.<br>
	 * This method accounts for stats, skills, shields, and critical hits.<br>
	 * It also applies PvP and PvE specific multipliers based on class balance.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} receiving the damage.
	 * @param skill The {@code Skill} being used, or {@code null} for a normal attack.
	 * @param shld The shield status of the target.
	 * @param crit Whether the attack is a critical hit.
	 * @param ss Whether a soulshot boost is active.
	 * @return The final calculated damage as a {@code double}.
	 */
	public static double calcPhysDam(Creature attacker, Creature target, Skill skill, byte shld, boolean crit, boolean ss)
	{
		final boolean isPvP = attacker.isPlayable() && target.isPlayable();
		final boolean isPvE = attacker.isPlayable() && target.isAttackable();
		final double proximityBonus = attacker.isBehind(target) ? 1.2 : attacker.isInFrontOf(target) ? 1 : 1.1; // Behind: +20% - Side: +10%
		double damage = attacker.getPAtk();
		double defence = target.getPDef(attacker);
		
		// Defense bonuses in PvP fight
		if (isPvP)
		{
			defence *= (skill == null) ? target.getStat().getValue(Stat.PVP_PHYSICAL_DEF, 1) : target.getStat().getValue(Stat.PVP_PHYS_SKILL_DEF, 1);
			defence *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DEFENCE_MULTIPLIERS[target.asPlayer().getPlayerClass().getId()];
		}
		
		switch (shld)
		{
			case SHIELD_DEFENSE_SUCCEED:
			{
				if (!PlayerConfig.ALT_GAME_SHIELD_BLOCKS)
				{
					defence += target.getShldDef();
				}
				break;
			}
			case SHIELD_DEFENSE_PERFECT_BLOCK: // perfect block
			{
				return 1;
			}
		}
		
		// Add soulshot boost, on the skill power as well for the skills that boost it.
		final int ssBoost = ss ? 2 : 1;
		if (skill == null)
		{
			damage *= ssBoost;
		}
		else if (skill.isSoulshotPowerBoost())
		{
			damage = (damage + skill.getPower(attacker, target, isPvP, isPvE)) * ssBoost;
		}
		else
		{
			damage = (damage * ssBoost) + skill.getPower(attacker, target, isPvP, isPvE);
		}
		if (crit)
		{
			// H5 Damage Formula
			damage = 2 * attacker.getStat().getValue(Stat.CRITICAL_DAMAGE, 1) * attacker.getStat().getPositionTypeValue(Stat.CRITICAL_DAMAGE, Position.getPosition(attacker, target)) * target.getStat().getValue(Stat.DEFENCE_CRITICAL_DAMAGE, 1) * ((76 * damage * proximityBonus) / defence);
			damage += ((attacker.getStat().getValue(Stat.CRITICAL_DAMAGE_ADD, 0) * 77) / defence);
			damage += target.getStat().getValue(Stat.DEFENCE_CRITICAL_DAMAGE_ADD, 0);
			
			if (skill == null)
			{
				if (isPvP)
				{
					damage *= ClassBalanceConfig.PVP_PHYSICAL_ATTACK_CRITICAL_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
				}
				else if (isPvE)
				{
					damage *= ClassBalanceConfig.PVE_PHYSICAL_ATTACK_CRITICAL_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
				}
			}
			else
			{
				if (isPvP)
				{
					damage *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_CRITICAL_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
				}
				else if (isPvE)
				{
					damage *= ClassBalanceConfig.PVE_PHYSICAL_SKILL_CRITICAL_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
				}
			}
		}
		else
		{
			damage = (76 * damage * proximityBonus) / defence;
		}
		
		damage *= calcAttackTraitBonus(attacker, target);
		
		// Weapon random damage.
		if (((skill == null) && PlayerConfig.RANDOMIZE_AUTO_ATTACK_DAMAGE) || ((skill != null) && PlayerConfig.RANDOMIZE_PHYSICAL_SKILL_DAMAGE))
		{
			damage *= attacker.getRandomDamageMultiplier();
		}
		
		if ((shld > 0) && PlayerConfig.ALT_GAME_SHIELD_BLOCKS)
		{
			damage -= target.getShldDef();
			if (damage < 0)
			{
				damage = 0;
			}
		}
		
		if ((damage > 0) && (damage < 1))
		{
			damage = 1;
		}
		else if (damage < 0)
		{
			damage = 0;
		}
		
		// Dmg bonuses in PvP fight
		if (isPvP)
		{
			final int playerClassId = attacker.asPlayer().getPlayerClass().getId();
			if (skill == null)
			{
				damage *= attacker.getStat().getValue(Stat.PVP_PHYSICAL_DMG, 1);
				damage *= ClassBalanceConfig.PVP_PHYSICAL_ATTACK_DAMAGE_MULTIPLIERS[playerClassId];
			}
			else
			{
				damage *= attacker.getStat().getValue(Stat.PVP_PHYS_SKILL_DMG, 1);
				damage *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DAMAGE_MULTIPLIERS[playerClassId];
			}
		}
		
		// Physical skill dmg boost
		if (skill != null)
		{
			damage = attacker.getStat().getValue(Stat.PHYSICAL_SKILL_POWER, damage);
		}
		
		damage *= calcAttributeBonus(attacker, target, skill);
		if (target.isAttackable())
		{
			final Weapon weapon = attacker.getActiveWeaponItem();
			if ((weapon != null) && ((weapon.getItemType() == WeaponType.BOW) || (weapon.getItemType() == WeaponType.CROSSBOW)))
			{
				if (skill != null)
				{
					damage *= attacker.getStat().getValue(Stat.PVE_BOW_SKILL_DMG, 1);
				}
				else
				{
					damage *= attacker.getStat().getValue(Stat.PVE_BOW_DMG, 1);
				}
			}
			else
			{
				damage *= attacker.getStat().getValue(Stat.PVE_PHYSICAL_DMG, 1);
				
				if (attacker.isPlayable())
				{
					if (skill == null)
					{
						damage *= ClassBalanceConfig.PVE_PHYSICAL_ATTACK_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
					}
					else
					{
						damage *= ClassBalanceConfig.PVE_PHYSICAL_SKILL_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
					}
				}
			}
			
			if (!target.isRaid() && !target.isRaidMinion() && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY))
			{
				final Player attackerPlayer = attacker.asPlayer();
				if ((attackerPlayer != null) && ((target.getLevel() - attackerPlayer.getLevel()) >= 2))
				{
					final int levelDiff = target.getLevel() - attackerPlayer.getLevel() - 1;
					if (skill != null)
					{
						if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length)
						{
							damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
						}
						else
						{
							damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
						}
					}
					else if (crit)
					{
						if (levelDiff >= NpcConfig.NPC_CRIT_DMG_PENALTY.length)
						{
							damage *= NpcConfig.NPC_CRIT_DMG_PENALTY[NpcConfig.NPC_CRIT_DMG_PENALTY.length - 1];
						}
						else
						{
							damage *= NpcConfig.NPC_CRIT_DMG_PENALTY[levelDiff];
						}
					}
					else
					{
						if (levelDiff >= NpcConfig.NPC_DMG_PENALTY.length)
						{
							damage *= NpcConfig.NPC_DMG_PENALTY[NpcConfig.NPC_DMG_PENALTY.length - 1];
						}
						else
						{
							damage *= NpcConfig.NPC_DMG_PENALTY[levelDiff];
						}
					}
				}
			}
		}
		
		return damage;
	}
	
	/**
	 * Calculates the final magical damage dealt by an attacker to a target.<br>
	 * This method accounts for defense, shield blocks, and skill power.<br>
	 * It also applies PvP/PvE multipliers, critical hits, and random damage factors.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} receiving the attack.
	 * @param skill The {@code Skill} being used for the attack.
	 * @param shld The shield defense status of the target.
	 * @param sps Whether the attack is a spirit shot.
	 * @param bss Whether the attack is a bonus spirit shot.
	 * @param mcrit Whether the attack is a magical critical hit.
	 * @return The final calculated damage as a {@code double}.
	 */
	public static double calcMagicDam(Creature attacker, Creature target, Skill skill, byte shld, boolean sps, boolean bss, boolean mcrit)
	{
		double mDef = target.getMDef(attacker, skill);
		switch (shld)
		{
			case SHIELD_DEFENSE_SUCCEED:
			{
				mDef += target.getShldDef();
				break;
			}
			case SHIELD_DEFENSE_PERFECT_BLOCK:
			{
				return 1;
			}
		}
		
		double mAtk = attacker.getMAtk();
		final boolean isPvP = attacker.isPlayable() && target.isPlayable();
		final boolean isPvE = attacker.isPlayable() && target.isAttackable();
		
		// PvP bonuses for defense
		if (isPvP)
		{
			if (skill.isMagic())
			{
				mDef *= target.getStat().getValue(Stat.PVP_MAGICAL_DEF, 1);
				mDef *= ClassBalanceConfig.PVP_MAGICAL_SKILL_DEFENCE_MULTIPLIERS[target.asPlayer().getPlayerClass().getId()];
			}
			else
			{
				mDef *= target.getStat().getValue(Stat.PVP_PHYS_SKILL_DEF, 1);
				mDef *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DEFENCE_MULTIPLIERS[target.asPlayer().getPlayerClass().getId()];
			}
		}
		
		// Bonus Spirit shot
		mAtk *= bss ? 4 : sps ? 2 : 1;
		
		// MDAM Formula.
		double damage = ((91 * Math.sqrt(mAtk)) / mDef) * skill.getPower(attacker, target, isPvP, isPvE);
		
		// Failure calculation
		if (PlayerConfig.ALT_GAME_MAGICFAILURES && !calcMagicSuccess(attacker, target, skill))
		{
			if (attacker.isPlayer())
			{
				if (calcMagicSuccess(attacker, target, skill) && ((target.getLevel() - attacker.getLevel()) <= 9))
				{
					if (skill.hasEffectType(EffectType.HP_DRAIN))
					{
						attacker.sendPacket(SystemMessageId.DRAIN_WAS_ONLY_50_PERCENT_SUCCESSFUL);
					}
					else
					{
						attacker.sendPacket(SystemMessageId.YOUR_ATTACK_HAS_FAILED);
					}
					
					damage /= 2;
				}
				else
				{
					final SystemMessage sm = new SystemMessage(SystemMessageId.C1_HAS_RESISTED_YOUR_S2);
					sm.addString(target.getName());
					sm.addSkillName(skill);
					attacker.sendPacket(sm);
					damage = 1;
				}
			}
			
			if (target.isPlayer())
			{
				final SystemMessage sm = (skill.hasEffectType(EffectType.HP_DRAIN)) ? new SystemMessage(SystemMessageId.YOU_RESISTED_C1_S_DRAIN) : new SystemMessage(SystemMessageId.YOU_RESISTED_C1_S_MAGIC);
				sm.addString(attacker.getName());
				target.sendPacket(sm);
			}
		}
		else if (mcrit)
		{
			damage *= attacker.isPlayer() && target.isPlayer() ? 2.5 : 3;
			damage *= attacker.getStat().getValue(Stat.MAGIC_CRIT_DMG, 1);
			
			if (attacker.isPlayable())
			{
				final int playerClassId = attacker.asPlayer().getPlayerClass().getId();
				damage *= target.isPlayable() ? ClassBalanceConfig.PVP_MAGICAL_SKILL_CRITICAL_DAMAGE_MULTIPLIERS[playerClassId] : ClassBalanceConfig.PVE_MAGICAL_SKILL_CRITICAL_DAMAGE_MULTIPLIERS[playerClassId];
			}
		}
		
		// Weapon random damage.
		if (PlayerConfig.RANDOMIZE_MAGICAL_SKILL_DAMAGE)
		{
			damage *= attacker.getRandomDamageMultiplier();
		}
		
		// PvP bonuses for damage
		if (isPvP)
		{
			final Stat stat;
			if (skill.isMagic())
			{
				stat = Stat.PVP_MAGICAL_DMG;
				damage *= ClassBalanceConfig.PVP_MAGICAL_SKILL_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
			}
			else
			{
				stat = Stat.PVP_PHYS_SKILL_DMG;
				damage *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DAMAGE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
			}
			damage *= attacker.getStat().getValue(stat, 1);
		}
		
		damage *= calcAttributeBonus(attacker, target, skill);
		
		if (target.isAttackable())
		{
			damage *= attacker.getStat().getValue(Stat.PVE_MAGICAL_DMG, 1);
			
			final Player attackerPlayer = attacker.asPlayer();
			if (attackerPlayer != null)
			{
				damage *= ClassBalanceConfig.PVE_MAGICAL_SKILL_DAMAGE_MULTIPLIERS[attackerPlayer.getPlayerClass().getId()];
				
				if (!target.isRaid() && !target.isRaidMinion() && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY) && ((target.getLevel() - attackerPlayer.getLevel()) >= 2))
				{
					final int levelDiff = target.getLevel() - attackerPlayer.getLevel() - 1;
					if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length)
					{
						damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
					}
					else
					{
						damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
					}
				}
			}
		}
		
		return damage;
	}
	
	/**
	 * Calculates the magic damage dealt by a {@code Cubic} attacker to a target.<br>
	 * This method accounts for magical defense, shield status, and skill power.<br>
	 * It also handles magic failure logic and critical hit multipliers.
	 * @param attacker The {@code Cubic} entity performing the attack.
	 * @param target The {@code Creature} receiving the damage.
	 * @param skill The {@code Skill} being used for the attack.
	 * @param mcrit A boolean indicating if the magic hit is a critical strike.
	 * @param shld The shield status of the target during the hit.
	 * @return The final calculated magic damage as a {@code double}.
	 */
	public static double calcMagicDam(Cubic attacker, Creature target, Skill skill, boolean mcrit, byte shld)
	{
		double mDef = target.getMDef(attacker.getOwner(), skill);
		switch (shld)
		{
			case SHIELD_DEFENSE_SUCCEED:
			{
				mDef += target.getShldDef(); // kamael
				break;
			}
			case SHIELD_DEFENSE_PERFECT_BLOCK: // perfect block
			{
				return 1;
			}
		}
		
		final int mAtk = attacker.getCubicPower();
		final boolean isPvP = target.isPlayable();
		final boolean isPvE = target.isAttackable();
		
		// Cubics MDAM Formula (similar to PDAM formula, but using 91 instead of 70, also resisted by mDef).
		double damage = 91 * ((mAtk + skill.getPower(isPvP, isPvE)) / mDef);
		
		// Failure calculation
		final Player owner = attacker.getOwner();
		if (PlayerConfig.ALT_GAME_MAGICFAILURES && !calcMagicSuccess(owner, target, skill))
		{
			if (calcMagicSuccess(owner, target, skill) && ((target.getLevel() - skill.getMagicLevel()) <= 9))
			{
				if (skill.hasEffectType(EffectType.HP_DRAIN))
				{
					owner.sendPacket(SystemMessageId.DRAIN_WAS_ONLY_50_PERCENT_SUCCESSFUL);
				}
				else
				{
					owner.sendPacket(SystemMessageId.YOUR_ATTACK_HAS_FAILED);
				}
				
				damage /= 2;
			}
			else
			{
				final SystemMessage sm = new SystemMessage(SystemMessageId.C1_HAS_RESISTED_YOUR_S2);
				sm.addString(target.getName());
				sm.addSkillName(skill);
				owner.sendPacket(sm);
				damage = 1;
			}
			
			if (target.isPlayer())
			{
				if (skill.hasEffectType(EffectType.HP_DRAIN))
				{
					final SystemMessage sm = new SystemMessage(SystemMessageId.YOU_RESISTED_C1_S_DRAIN);
					sm.addString(owner.getName());
					target.sendPacket(sm);
				}
				else
				{
					final SystemMessage sm = new SystemMessage(SystemMessageId.YOU_RESISTED_C1_S_MAGIC);
					sm.addString(owner.getName());
					target.sendPacket(sm);
				}
			}
		}
		else if (mcrit)
		{
			damage *= 3;
		}
		
		damage *= calcAttributeBonus(owner, target, skill);
		
		if (isPvE)
		{
			damage *= owner.getStat().getValue(Stat.PVE_MAGICAL_DMG, 1);
			damage *= ClassBalanceConfig.PVE_MAGICAL_SKILL_DAMAGE_MULTIPLIERS[owner.getPlayerClass().getId()];
			
			final int targetLevel = target.getLevel();
			if (!target.isRaid() && !target.isRaidMinion() && (targetLevel >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY) && ((targetLevel - owner.getLevel()) >= 2))
			{
				final int levelDiff = targetLevel - attacker.getOwner().getLevel() - 1;
				if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length)
				{
					damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
				}
				else
				{
					damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
				}
			}
		}
		
		return damage;
	}
	
	/**
	 * Determines if an attack from the {@code attacker} results in a critical hit on the {@code target}.<br>
	 * This method checks various stats and conditions to see if the damage should be multiplied.
	 * @param attacker The {@code Creature} performing the action.
	 * @param target The {@code Creature} receiving the action.
	 * @return {@code true} if the hit is a critical hit, {@code false} otherwise.
	 */
	public static boolean calcCrit(Creature attacker, Creature target)
	{
		return calcCrit(attacker, target, null);
	}
	
	/**
	 * Determines if an attack results in a critical hit.<br>
	 * This method calculates the critical rate based on the attacker's stats and the skill used.<br>
	 * It also applies multipliers for PvP or PvE scenarios based on the player class.<br>
	 * Finally, it compares the calculated rate against a random value to decide the outcome.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} receiving the attack.
	 * @param skill The {@code Skill} being used, or {@code null} for a basic attack.
	 * @return {@code true} if the hit is a critical hit, {@code false} otherwise.
	 */
	public static boolean calcCrit(Creature attacker, Creature target, Skill skill)
	{
		double rate;
		if (skill != null)
		{
			rate = skill.getBaseCritRate() * 10 * BaseStat.STR.calcBonus(attacker);
		}
		else
		{
			rate = attacker.getStat().getCriticalHit() * attacker.getStat().getPositionTypeValue(Stat.CRITICAL_RATE, Position.getPosition(attacker, target));
		}
		
		final boolean isPvP = attacker.isPlayable() && target.isPlayable();
		if (skill == null)
		{
			if (isPvP)
			{
				rate *= ClassBalanceConfig.PVP_PHYSICAL_ATTACK_CRITICAL_CHANCE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
			}
			else if (attacker.isPlayable() && target.isAttackable()) // isPvE
			{
				rate *= ClassBalanceConfig.PVE_PHYSICAL_ATTACK_CRITICAL_CHANCE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
			}
		}
		else
		{
			if (isPvP)
			{
				rate *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_CRITICAL_CHANCE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
			}
			else if (attacker.isPlayable() && target.isAttackable()) // isPvE
			{
				rate *= ClassBalanceConfig.PVE_PHYSICAL_SKILL_CRITICAL_CHANCE_MULTIPLIERS[attacker.asPlayer().getPlayerClass().getId()];
			}
		}
		
		return (target.getStat().getValue(Stat.DEFENCE_CRITICAL_RATE, rate) + target.getStat().getValue(Stat.DEFENCE_CRITICAL_RATE_ADD, 0)) > Rnd.get(1000);
	}
	
	/**
	 * Determines if a magic critical hit occurs based on a given rate.<br>
	 * It compares the {@code mRate} against a random value between 0 and 1000.
	 * @param mRate The chance for a magic critical hit to occur.
	 * @return {@code true} if the hit is a critical success, {@code false} otherwise.
	 */
	public static boolean calcMCrit(double mRate)
	{
		return mRate > Rnd.get(1000);
	}
	
	/**
	 * Determines if an attack successfully breaks the target's current action.<br>
	 * This method checks conditions like channeling and specific status effects.<br>
	 * It calculates a success rate based on damage and the target's stats.
	 * @param target The {@code Creature} being attacked.
	 * @param dmg The amount of damage dealt by the attack.
	 * @return {@code true} if the attack break succeeds, {@code false} otherwise.
	 */
	public static boolean calcAtkBreak(Creature target, double dmg)
	{
		if (target.isChanneling())
		{
			return false;
		}
		
		double init = 0;
		
		if (PlayerConfig.ALT_GAME_CANCEL_CAST && target.isCastingNow())
		{
			init = 15;
		}
		
		if (PlayerConfig.ALT_GAME_CANCEL_BOW && target.isAttackingNow())
		{
			final Weapon wpn = target.getActiveWeaponItem();
			if ((wpn != null) && (wpn.getItemType() == WeaponType.BOW))
			{
				init = 15;
			}
		}
		
		if (target.isRaid() || target.isInvul() || (init <= 0))
		{
			return false; // No attack break
		}
		
		// Chance of break is higher with higher dmg.
		init += Math.sqrt(13 * dmg);
		
		// Chance is affected by target MEN.
		init -= ((BaseStat.MEN.calcBonus(target) * 100) - 100);
		
		// Calculate all modifiers for ATTACK_CANCEL.
		double rate = target.getStat().getValue(Stat.ATTACK_CANCEL, init);
		
		// Adjust the rate to be between 1 and 99.
		rate = Math.clamp(rate, 1, 99);
		
		return Rnd.get(100) < rate;
	}
	
	/**
	 * Calculates the attack speed for a creature.<br>
	 * This method determines the delay between attacks based on a provided rate.<br>
	 * It returns a default value of {@code 2700} if the rate is less than {@code 2}.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} receiving the attack.
	 * @param rate The multiplier used to determine the speed of the attack.
	 * @return The calculated attack speed as an {@code int}.
	 */
	public static int calcPAtkSpd(Creature attacker, Creature target, double rate)
	{
		// Measured Oct 2006 by Tank6585, formula by Sami.
		// attack speed 312 equals 1500 ms delay... (or 300 + 40 ms delay?)
		if (rate < 2)
		{
			return 2700;
		}
		
		return (int) (470000 / rate);
	}
	
	/**
	 * Calculates the attack speed for a specific skill.<br>
	 * This method determines the speed based on whether the skill is magic or physical.<br>
	 * It uses the attacker's stats and the provided skill time to return an integer value.
	 * @param attacker The {@code Creature} performing the action.
	 * @param skill The {@code Skill} being used.
	 * @param skillTime The base time of the {@code Skill}.
	 * @return The calculated attack speed as an {@code int}.
	 */
	public static int calcAtkSpd(Creature attacker, Skill skill, double skillTime)
	{
		if (skill.isMagic())
		{
			return (int) ((skillTime / attacker.getMAtkSpd()) * 333);
		}
		
		return (int) ((skillTime / attacker.getPAtkSpd()) * 300);
	}
	
	/**
	 * Determines if an attack from one creature successfully hits another.<br>
	 * This method calculates the hit probability based on accuracy and evasion rates.<br>
	 * It also applies bonuses from specific combat conditions.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} being attacked.
	 * @return {@code true} if the attack hits, and {@code false} if it misses.
	 */
	public static boolean calcHitMiss(Creature attacker, Creature target)
	{
		int chance = (80 + (2 * (attacker.getAccuracy() - target.getEvasionRate()))) * 10;
		
		// Get additional bonus from the conditions when you are attacking.
		chance *= HitConditionBonusData.getInstance().getConditionBonus(attacker, target);
		
		chance = Math.max(chance, 200);
		chance = Math.min(chance, 980);
		
		return chance < Rnd.get(1000);
	}
	
	/**
	 * Calculates the result of a shield block attempt.<br>
	 * This method determines if a target successfully blocks an attack based on their stats and position.<br>
	 * It handles special cases like bow multipliers and perfect block chances.
	 * @param attacker The creature performing the attack.
	 * @param target The creature attempting to block with a shield.
	 * @param skill The skill being used for the attack.
	 * @param sendSysMsg Whether to send a system message to the player if they succeed.
	 * @param crit Whether the attack is a critical hit, which triples the block rate.
	 * @return A byte representing the result of the shield defense.
	 */
	public static byte calcShldUse(Creature attacker, Creature target, Skill skill, boolean sendSysMsg, boolean crit)
	{
		if ((skill != null) && skill.ignoreShield())
		{
			return 0;
		}
		
		final ItemTemplate item = target.getSecondaryWeaponItem();
		if ((item == null) || !(item instanceof Armor) || (((Armor) item).getItemType() == ArmorType.SIGIL))
		{
			return 0;
		}
		
		double shldRate = target.getStat().getValue(Stat.SHIELD_RATE, 0) * BaseStat.DEX.calcBonus(target);
		if (shldRate <= 1e-6)
		{
			return 0;
		}
		
		final int degreeside = (int) target.getStat().getValue(Stat.SHIELD_DEFENCE_ANGLE, 0) + 120;
		if ((degreeside < 360) && (Math.abs(Math.IEEEremainder(target.calculateDirectionTo(attacker) - LocationUtil.convertHeadingToDegree(target.getHeading()), 360.0)) > (degreeside / 2)))
		{
			return 0;
		}
		
		byte shldSuccess = SHIELD_DEFENSE_FAILED;
		
		// If attacker use bow and target wear shield, shield block rate is multiplied by 1.3 (30%).
		final Weapon atWeapon = attacker.getActiveWeaponItem();
		if ((atWeapon != null) && (atWeapon.getItemType() == WeaponType.BOW))
		{
			shldRate *= 1.3;
		}
		
		// Critical hits are blocked three times as often.
		if (crit)
		{
			shldRate *= 3;
		}
		
		if ((shldRate > 0) && ((100 - PlayerConfig.ALT_PERFECT_SHLD_BLOCK) < Rnd.get(100)))
		{
			shldSuccess = SHIELD_DEFENSE_PERFECT_BLOCK;
		}
		else if (shldRate > Rnd.get(100))
		{
			shldSuccess = SHIELD_DEFENSE_SUCCEED;
		}
		
		if (sendSysMsg && target.isPlayer())
		{
			final Player enemy = target.asPlayer();
			
			switch (shldSuccess)
			{
				case SHIELD_DEFENSE_SUCCEED:
				{
					enemy.sendPacket(SystemMessageId.YOUR_SHIELD_DEFENSE_HAS_SUCCEEDED);
					break;
				}
				case SHIELD_DEFENSE_PERFECT_BLOCK:
				{
					enemy.sendPacket(SystemMessageId.YOUR_EXCELLENT_SHIELD_DEFENSE_WAS_A_SUCCESS);
					break;
				}
			}
		}
		
		return shldSuccess;
	}
	
	/**
	 * Calculates the result of a shield block attempt against a non-critical attack.
	 * @param attacker The creature performing the attack.
	 * @param target The creature attempting to block with a shield.
	 * @param skill The skill being used for the attack.
	 * @param sendSysMsg Whether to send a system message to the player if they succeed.
	 * @return A byte representing the result of the shield defense.
	 */
	public static byte calcShldUse(Creature attacker, Creature target, Skill skill, boolean sendSysMsg)
	{
		return calcShldUse(attacker, target, skill, sendSysMsg, false);
	}
	
	/**
	 * Calculates the shield usage value for a specific attack.<br>
	 * This method determines how much of the shield is consumed during an action.
	 * @param attacker The {@code Creature} performing the action.
	 * @param target The {@code Creature} receiving the action.
	 * @param skill The {@code Skill} being used for the attack.
	 * @return A {@code byte} representing the shield usage amount.
	 */
	public static byte calcShldUse(Creature attacker, Creature target, Skill skill)
	{
		return calcShldUse(attacker, target, skill, true);
	}
	
	/**
	 * Calculates the shield usage value for a specific interaction.<br>
	 * This method determines how much of the {@code Creature} shield is consumed.
	 * @param attacker The {@code Creature} performing the action.
	 * @param target The {@code Creature} receiving the action.
	 * @return The calculated shield usage as a {@code byte}.
	 */
	public static byte calcShldUse(Creature attacker, Creature target)
	{
		return calcShldUse(attacker, target, null, true);
	}
	
	/**
	 * Determines if a magic skill successfully hits the target.<br>
	 * This method checks for debuff blocks and calculates hit probability based on magic attack and defense.
	 * @param actor The creature performing the action.
	 * @param target The creature receiving the action.
	 * @param skill The skill being used.
	 * @return {@code true} if the hit is successful, {@code false} otherwise.
	 */
	public static boolean calcMagicAffected(Creature actor, Creature target, Skill skill)
	{
		// TODO: CHECK/FIX THIS FORMULA UP!!
		double defence = 0;
		if (skill.isActive() && skill.hasNegativeEffect())
		{
			defence = target.getMDef(actor, skill);
		}
		
		final double attack = 2 * actor.getMAtk() * calcGeneralTraitBonus(actor, target, skill.getTraitType(), false);
		double d = (attack - defence) / (attack + defence);
		
		if (skill.isDebuff())
		{
			if (target.getStat().getValue(Stat.DEBUFF_IMMUNITY, 0) > 0)
			{
				return false;
			}
		}
		
		d += 0.5 * Rnd.nextGaussian();
		return d > 0;
	}
	
	/**
	 * Calculates the damage modifier based on level differences.<br>
	 * This method considers both the {@code Skill} level bonus and the difference between the attacker and target levels.
	 * @param attacker The {@code Creature} performing the action.
	 * @param target The {@code Creature} receiving the action.
	 * @param skill The {@code Skill} being used to calculate the modifier.
	 * @return The final calculated level bonus multiplier as a {@code double}.
	 */
	public static double calcLvlBonusMod(Creature attacker, Creature target, Skill skill)
	{
		final int attackerLvl = skill.getMagicLevel() > 0 ? skill.getMagicLevel() : attacker.getLevel();
		final double skillLevelBonusRateMod = 1 + (skill.getLvlBonusRate() / 100.);
		final double lvlMod = 1 + ((attackerLvl - target.getLevel()) / 100.);
		return skillLevelBonusRateMod * lvlMod;
	}
	
	/**
	 * Determines if a skill effect successfully applies to a target.<br>
	 * This method checks for object types, debuff resistances, and activation rates.<br>
	 * It calculates the final success chance based on various modifiers.
	 * @param attacker The {@code Creature} performing the action.
	 * @param target The {@code Creature} receiving the effect.
	 * @param skill The {@code Skill} being used.
	 * @return {@code true} if the effect is successfully applied, {@code false} otherwise.
	 */
	public static boolean calcEffectSuccess(Creature attacker, Creature target, Skill skill)
	{
		// Dead targets, such as the corpse of Corpse Plague, and static objects can not receive continuous effects.
		if (target.isDead() || target.isDoor() || (target instanceof SiegeFlag) || (target instanceof StaticObject))
		{
			return false;
		}
		
		final boolean isDebuff = skill.isDebuff();
		if (isDebuff && (target.getStat().getValue(Stat.DEBUFF_IMMUNITY, 0) > 0))
		{
			final SystemMessage sm = new SystemMessage(SystemMessageId.C1_HAS_RESISTED_YOUR_S2);
			sm.addString(target.getName());
			sm.addSkillName(skill);
			attacker.sendPacket(sm);
			return false;
		}
		
		// Buffs from others do not land on a target immune to buffs.
		if (!isDebuff && (attacker != target) && (target.getStat().getValue(Stat.BUFF_IMMUNITY, 0) > 0))
		{
			return false;
		}
		
		final int activateRate = skill.getActivateRate();
		final BaseStat basicProperty = skill.getBasicProperty();
		if ((activateRate == -1) || (activateRate > 99) || (basicProperty == BaseStat.NONE))
		{
			return true;
		}
		
		int magicLevel = skill.getMagicLevel();
		if (magicLevel <= -1)
		{
			magicLevel = target.getLevel() + 3;
		}
		
		int targetBaseStat = 0;
		switch (basicProperty)
		{
			case STR:
			{
				targetBaseStat = target.getSTR();
				break;
			}
			case DEX:
			{
				targetBaseStat = target.getDEX();
				break;
			}
			case CON:
			{
				targetBaseStat = target.getCON();
				break;
			}
			case INT:
			{
				targetBaseStat = target.getINT();
				break;
			}
			case MEN:
			{
				targetBaseStat = target.getMEN();
				break;
			}
			case WIT:
			{
				targetBaseStat = target.getWIT();
				break;
			}
		}
		
		final double baseMod = ((((((magicLevel - target.getLevel()) + 3) * skill.getLvlBonusRate()) + activateRate) + 30.0) - targetBaseStat);
		final double elementMod = calcAttributeBonus(attacker, target, skill);
		final double traitMod = calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false);
		final double buffDebuffMod = 1 + (target.getStat().getValue(isDebuff ? Stat.DEBUFF_VULN : Stat.BUFF_VULN, 1) / 100);
		double mAtkMod = 1;
		
		if (skill.isMagic())
		{
			final double mAtk = attacker.getMAtk();
			double val = 0;
			if (attacker.isChargedShot(ShotType.BLESSED_SPIRITSHOTS))
			{
				val = mAtk * 3.0; // 3.0 is the blessed spiritshot multiplier.
			}
			
			val += mAtk;
			val = (Math.sqrt(val) / target.getMDef(null, null)) * 11.0;
			mAtkMod = val;
		}
		
		final double rate = baseMod * elementMod * traitMod * mAtkMod * buffDebuffMod;
		final double finalRate = traitMod > 0 ? Math.clamp(rate, skill.getMinChance(), skill.getMaxChance()) : 0;
		
		if (finalRate <= Rnd.get(100))
		{
			final SystemMessage sm = new SystemMessage(SystemMessageId.C1_HAS_RESISTED_YOUR_S2);
			sm.addString(target.getName());
			sm.addSkillName(skill);
			attacker.sendPacket(sm);
			return false;
		}
		
		return true;
	}
	
	/**
	 * Determines if a cubic skill successfully hits the target.<br>
	 * This method checks for debuff immunity, perfect blocks, and reflections.<br>
	 * It calculates the success rate based on various modifiers like traits, levels, and elements.<br>
	 * Finally, it returns {@code true} if the random roll is within the calculated range.
	 * @param attacker The {@code Cubic} entity performing the action.
	 * @param target The {@code Creature} being targeted by the skill.
	 * @param skill The {@code Skill} object containing the effect data.
	 * @param shld The shield state of the target.
	 * @return {@code true} if the skill succeeds, {@code false} otherwise.
	 */
	public static boolean calcCubicSkillSuccess(Cubic attacker, Creature target, Skill skill, byte shld)
	{
		if (skill.isDebuff())
		{
			if (skill.getPower() == -1)
			{
				return true;
			}
			else if (target.getStat().getValue(Stat.DEBUFF_IMMUNITY, 0) > 0)
			{
				return false;
			}
		}
		
		// Perfect Shield Block.
		if (shld == SHIELD_DEFENSE_PERFECT_BLOCK)
		{
			return false;
		}
		
		// If target reflect this skill then the effect will fail.
		if (calcBuffDebuffReflection(target, skill))
		{
			return false;
		}
		
		final int activateRate = skill.getActivateRate();
		final BaseStat basicProperty = skill.getBasicProperty();
		if ((activateRate == -1) || (activateRate > 99) || (basicProperty == BaseStat.NONE))
		{
			return true;
		}
		
		// Calculate BaseRate.
		final double baseRate = activateRate > 0 ? activateRate : skill.getPower();
		final double statMod = basicProperty.calcBonus(target);
		double rate = (baseRate / statMod);
		
		// Resist Modifier.
		final double resMod = calcGeneralTraitBonus(attacker.getOwner(), target, skill.getTraitType(), false);
		rate *= resMod;
		
		// Lvl Bonus Modifier.
		final double lvlBonusMod = calcLvlBonusMod(attacker.getOwner(), target, skill);
		rate *= lvlBonusMod;
		
		// Element Modifier.
		final double elementMod = calcAttributeBonus(attacker.getOwner(), target, skill);
		rate *= elementMod;
		
		// Add Matk/Mdef Bonus (TODO: Pending)
		
		// Check the Rate Limits.
		final double finalRate = Math.clamp(rate, skill.getMinChance(), skill.getMaxChance());
		
		return (Rnd.get(100) < finalRate);
	}
	
	/**
	 * Determines if a magic skill successfully hits the target.<br>
	 * This method calculates success based on level differences, accuracy, and resistance.<br>
	 * It returns {@code true} if the hit is successful and {@code false} otherwise.
	 * @param attacker The creature performing the attack.
	 * @param target The creature receiving the attack.
	 * @param skill The skill being used for the calculation.
	 * @return {@code true} if the magic hit succeeds, {@code false} otherwise.
	 */
	public static boolean calcMagicSuccess(Creature attacker, Creature target, Skill skill)
	{
		if (skill.getPower() == -1)
		{
			return true;
		}
		
		final int targetLevel = target.getLevel();
		final double lvlModifier = MathUtil.pow(1.3, targetLevel - (PlayerConfig.CALCULATE_MAGIC_SUCCESS_BY_SKILL_MAGIC_LEVEL && (skill.getMagicLevel() > 0) ? skill.getMagicLevel() : attacker.getLevel()));
		float targetModifier = 1;
		if (target.isAttackable() && !target.isRaid() && !target.isRaidMinion() && (targetLevel >= NpcConfig.MIN_NPC_LEVEL_MAGIC_PENALTY))
		{
			final Player attackerPlayer = attacker.asPlayer();
			if ((attackerPlayer != null) && ((targetLevel - attackerPlayer.getLevel()) >= 3))
			{
				final int levelDiff = targetLevel - attackerPlayer.getLevel() - 2;
				if (levelDiff >= NpcConfig.NPC_SKILL_CHANCE_PENALTY.length)
				{
					targetModifier = NpcConfig.NPC_SKILL_CHANCE_PENALTY[NpcConfig.NPC_SKILL_CHANCE_PENALTY.length - 1];
				}
				else
				{
					targetModifier = NpcConfig.NPC_SKILL_CHANCE_PENALTY[levelDiff];
				}
			}
		}
		
		// General magic resist.
		final double resModifier = target.getStat().getValue(Stat.MAGIC_SUCCESS_RES, 1);
		final int rate = 100 - Math.round((float) (lvlModifier * targetModifier * resModifier));
		
		return (Rnd.get(100) < rate);
	}
	
	/**
	 * Calculates the magic damage dealt by an attacker to a target.<br>
	 * This method accounts for various factors including stats, skills, and special conditions.<br>
	 * It applies modifiers for spirit shots, critical hits, and class balances.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} receiving the damage.
	 * @param skill The {@code Skill} being used to perform the attack.
	 * @param shld The shield status of the target.
	 * @param sps Whether the attack is a spirit shot.
	 * @param bss Whether the attack is a bonus spirit shot.
	 * @param mcrit Whether the attack is a magic critical hit.
	 * @return The final calculated magic damage as a {@code double}.
	 */
	public static double calcManaDam(Creature attacker, Creature target, Skill skill, byte shld, boolean sps, boolean bss, boolean mcrit)
	{
		// Formula: (SQR(M.Atk)*Power*(Target Max MP/97))/M.Def
		double mAtk = attacker.getMAtk();
		double mDef = target.getMDef(attacker, skill);
		final boolean isPvP = attacker.isPlayable() && target.isPlayable();
		final boolean isPvE = attacker.isPlayable() && target.isAttackable();
		final double mp = target.getMaxMp();
		
		switch (shld)
		{
			case SHIELD_DEFENSE_SUCCEED:
			{
				mDef += target.getShldDef();
				break;
			}
			case SHIELD_DEFENSE_PERFECT_BLOCK: // perfect block
			{
				return 1;
			}
		}
		
		// Bonus Spiritshot
		mAtk *= bss ? 4 : sps ? 2 : 1;
		
		double damage = (Math.sqrt(mAtk) * skill.getPower(attacker, target, isPvP, isPvE) * (mp / 97)) / mDef;
		damage *= calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false);
		
		if (target.isAttackable())
		{
			damage *= attacker.getStat().getValue(Stat.PVE_MAGICAL_DMG, 1);
			
			final Player attackerPlayer = attacker.asPlayer();
			if (attackerPlayer != null)
			{
				damage *= ClassBalanceConfig.PVE_MAGICAL_SKILL_DAMAGE_MULTIPLIERS[attackerPlayer.getPlayerClass().getId()];
				
				if (!target.isRaid() && !target.isRaidMinion() && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY) && ((target.getLevel() - attackerPlayer.getLevel()) >= 2))
				{
					final int levelDiff = target.getLevel() - attackerPlayer.getLevel() - 1;
					if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length)
					{
						damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
					}
					else
					{
						damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
					}
				}
			}
		}
		
		// Failure calculation
		if (PlayerConfig.ALT_GAME_MAGICFAILURES && !calcMagicSuccess(attacker, target, skill))
		{
			if (attacker.isPlayer())
			{
				final SystemMessage sm = new SystemMessage(SystemMessageId.DAMAGE_IS_DECREASED_BECAUSE_C1_RESISTED_AGAINST_C2_S_MAGIC);
				sm.addString(target.getName());
				sm.addString(attacker.getName());
				attacker.sendPacket(sm);
				damage /= 2;
			}
			
			if (target.isPlayer())
			{
				final SystemMessage sm2 = new SystemMessage(SystemMessageId.C1_WEAKLY_RESISTED_C2_S_MAGIC);
				sm2.addString(target.getName());
				sm2.addString(attacker.getName());
				target.sendPacket(sm2);
			}
		}
		
		if (mcrit)
		{
			damage *= 3;
			attacker.sendPacket(SystemMessageId.MAGIC_CRITICAL_HIT);
		}
		
		return damage;
	}
	
	/**
	 * Calculates the final percentage of health restored by a skill.<br>
	 * This method applies bonuses based on the {@code caster}'s Wisdom stat.<br>
	 * It ensures the result stays within specific bounds and limits extra bonuses.
	 * @param baseRestorePercent The initial restoration percentage provided by the skill.
	 * @param caster The {@code Creature} performing the action.
	 * @return The final calculated restoration percentage as a {@code double}.
	 */
	public static double calculateSkillResurrectRestorePercent(double baseRestorePercent, Creature caster)
	{
		if ((baseRestorePercent == 0) || (baseRestorePercent == 100))
		{
			return baseRestorePercent;
		}
		
		double restorePercent = baseRestorePercent * BaseStat.WIT.calcBonus(caster);
		if ((restorePercent - baseRestorePercent) > 20.0)
		{
			restorePercent += 20.0;
		}
		
		restorePercent = Math.max(restorePercent, baseRestorePercent);
		restorePercent = Math.min(restorePercent, 90.0);
		
		return restorePercent;
	}
	
	/**
	 * Determines if a physical skill successfully evades an attack.<br>
	 * This method checks the target's evasion chance against a random roll.<br>
	 * It only applies to non-magic and non-debuff skills.
	 * @param creature The attacker performing the action.
	 * @param target The entity attempting to evade the attack.
	 * @param skill The skill being used for the calculation.
	 * @return {@code true} if the attack is dodged, {@code false} otherwise.
	 */
	public static boolean calcPhysicalSkillEvasion(Creature creature, Creature target, Skill skill)
	{
		if (skill.isMagic() || skill.isDebuff())
		{
			return false;
		}
		
		if (Rnd.get(100) < target.getStat().getValue(Stat.P_SKILL_EVASION, 0))
		{
			if (creature.isPlayer())
			{
				final SystemMessage sm = new SystemMessage(SystemMessageId.C1_DODGES_THE_ATTACK);
				sm.addString(target.getName());
				creature.asPlayer().sendPacket(sm);
			}
			
			if (target.isPlayer())
			{
				final SystemMessage sm = new SystemMessage(SystemMessageId.YOU_HAVE_AVOIDED_C1_S_ATTACK_2);
				sm.addString(creature.getName());
				target.asPlayer().sendPacket(sm);
			}
			
			return true;
		}
		
		return false;
	}
	
	/**
	 * Checks if a skill mastery effect should be applied to an actor.<br>
	 * This only applies to {@code Player} objects and non-static skills.<br>
	 * It calculates the chance based on the player's stats and class multipliers.
	 * @param actor The {@code Creature} performing the action.
	 * @param sk The {@code Skill} being used.
	 * @return {@code true} if the skill mastery effect triggers, {@code false} otherwise.
	 */
	public static boolean calcSkillMastery(Creature actor, Skill sk)
	{
		// Non players are not affected by Skill Mastery.
		if (!actor.isPlayer())
		{
			return false;
		}
		
		// Static Skills are not affected by Skill Mastery.
		if (sk.isStatic())
		{
			return false;
		}
		
		final int val = (int) actor.getStat().getValue(Stat.SKILL_CRITICAL, 0);
		if (val == 0)
		{
			return false;
		}
		
		double chance = 0;
		switch (val)
		{
			case 1:
			{
				chance = (BaseStat.STR).calcBonus(actor);
				break;
			}
			case 4:
			{
				chance = (BaseStat.INT).calcBonus(actor);
				break;
			}
		}
		
		chance *= actor.getStat().getValue(Stat.SKILL_CRITICAL_PROBABILITY, 1);
		return (Rnd.get(100) < (chance * ClassBalanceConfig.SKILL_MASTERY_CHANCE_MULTIPLIERS[actor.asPlayer().getPlayerClass().getId()]));
	}
	
	/**
	 * Calculates the damage multiplier based on elemental attributes.<br>
	 * It compares the attacker's element value against the target's defense.<br>
	 * The result is a multiplier between {@code 0.75} and {@code 1.25}.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} receiving the attack.
	 * @param skill The {@code Skill} being used to perform the attack.
	 * @return The calculated damage multiplier as a {@code double}.
	 */
	public static double calcAttributeBonus(Creature attacker, Creature target, Skill skill)
	{
		int attackAttribute;
		int defenceAttribute;
		
		if ((skill != null) && (skill.getElement() != -1))
		{
			final byte element = skill.getElement();
			attackAttribute = attacker.getAttackElementValue(element) + skill.getElementPower();
			defenceAttribute = target.getDefenseElementValue(element);
		}
		else
		{
			final byte attackElement = attacker.getAttackElement();
			attackAttribute = attacker.getAttackElementValue(attackElement);
			defenceAttribute = target.getDefenseElementValue(attackElement);
		}
		
		final int diff = attackAttribute - defenceAttribute;
		if (diff > 0)
		{
			return Math.min(1.025 + (Math.sqrt(MathUtil.pow(diff, 3) / 2) * 0.0001), 1.25);
		}
		else if (diff < 0)
		{
			return Math.max(0.975 - (Math.sqrt(MathUtil.pow(-diff, 3) / 2) * 0.0001), 0.75);
		}
		
		return 1;
	}
	
	/**
	 * Calculates and applies reflected damage from a melee attack.<br>
	 * This method checks if the {@code skill} is a melee attack before proceeding.<br>
	 * It determines if the reflection occurs based on the target's vengeance stats.<br>
	 * If successful, it reduces the {@code attacker}'s health by the calculated counter-damage.
	 * @param attacker The creature performing the initial attack.
	 * @param target The creature receiving the attack and reflecting damage.
	 * @param skill The {@code Skill} being used for the attack.
	 * @param crit A boolean indicating if the original hit was a critical strike.
	 */
	public static void calcDamageReflected(Creature attacker, Creature target, Skill skill, boolean crit)
	{
		// Only melee skills can be reflected.
		if (skill.isMagic() || (skill.getCastRange() > MELEE_ATTACK_RANGE))
		{
			return;
		}
		
		final double chance = target.getStat().getValue(Stat.VENGEANCE_SKILL_PHYSICAL_DAMAGE, 0);
		if (Rnd.get(100) < chance)
		{
			if (target.isPlayer())
			{
				final SystemMessage sm = new SystemMessage(SystemMessageId.YOU_COUNTERED_C1_S_ATTACK);
				sm.addString(attacker.getName());
				target.sendPacket(sm);
			}
			
			if (attacker.isPlayer())
			{
				final SystemMessage sm = new SystemMessage(SystemMessageId.C1_IS_PERFORMING_A_COUNTERATTACK);
				sm.addString(target.getName());
				attacker.sendPacket(sm);
			}
			
			double counterdmg = (((target.getPAtk() * 10.0) * 70.0) / attacker.getPDef(target));
			counterdmg *= calcWeaponTraitBonus(attacker, target);
			counterdmg *= calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false);
			counterdmg *= calcAttributeBonus(attacker, target, skill);
			attacker.reduceCurrentHp(counterdmg, target, skill);
			if (crit) // TODO: It counters multiple times depending on how much effects skill has not on critical, but gotta be verified first!
			{
				attacker.reduceCurrentHp(counterdmg, target, skill);
			}
		}
	}
	
	/**
	 * Determines if a debuff reflection occurs on a target.<br>
	 * This check only applies to skills that are debuffs and have an activation rate.<br>
	 * It compares the target's reflection stat against a random value between 0 and 100.
	 * @param target The {@code Creature} being affected by the skill.
	 * @param skill The {@code Skill} being used to apply the effect.
	 * @return {@code true} if the debuff is reflected, {@code false} otherwise.
	 */
	public static boolean calcBuffDebuffReflection(Creature target, Skill skill)
	{
		if (!skill.isDebuff() || (skill.getActivateRate() == -1))
		{
			return false;
		}
		
		final double reflectChance = target.getStat().getValue(skill.isMagic() ? Stat.REFLECT_SKILL_MAGIC : Stat.REFLECT_SKILL_PHYSIC, 0);
		return reflectChance > Rnd.get(100);
	}
	
	/**
	 * Calculates the damage taken by a {@code Creature} from falling.<br>
	 * This method returns {@code 0} if falling damage is disabled or height is negative.<br>
	 * The result depends on the creature's fall stat and maximum health.
	 * @param creature The {@code Creature} receiving the damage.
	 * @param fallHeight The distance of the fall in units.
	 * @return The calculated amount of fall damage as a {@code double}.
	 */
	public static double calcFallDam(Creature creature, int fallHeight)
	{
		if (!GeneralConfig.ENABLE_FALLING_DAMAGE || (fallHeight < 0))
		{
			return 0;
		}
		
		return creature.getStat().getValue(Stat.FALL, (fallHeight * creature.getMaxHp()) / 1000);
	}
	
	/**
	 * Determines if a physical blow successfully hits the target.<br>
	 * This method calculates the hit chance based on {@code DEX}, skill properties, and positioning.<br>
	 * It then compares the final rate against a random value to return {@code true} or {@code false}.
	 * @param creature The attacker performing the action.
	 * @param target The entity being attacked.
	 * @param skill The skill being used for the blow.
	 * @return {@code true} if the blow hits, {@code false} otherwise.
	 */
	public static boolean calcBlowSuccess(Creature creature, Creature target, Skill skill)
	{
		final double dexMod = BaseStat.DEX.calcBonus(creature);
		
		// Apply DEX Mod.
		final double blowChance = skill.getBlowChance();
		
		// Apply Position Bonus (TODO: values are unconfirmed, possibly custom, remove or update when confirmed).
		final double sideMod = (creature.isInFrontOf(target)) ? 1 : (creature.isBehind(target)) ? 2 : 1.5;
		
		// Apply all mods.
		final double baseRate = blowChance * dexMod * sideMod;
		
		// Apply blow rates
		final double rate = creature.getStat().getValue(Stat.BLOW_RATE, baseRate);
		return Rnd.get(100) < rate;
	}
	
	/**
	 * Calculates the list of buffs or debuffs to be removed from a target.<br>
	 * This method handles both buff stealing and debuff dispelling based on the provided slot.<br>
	 * It applies relevant modifiers like cancel vulnerability and proficiency where applicable.
	 * @param creature The creature performing the action.
	 * @param target The creature receiving the effects.
	 * @param skill The skill being used to trigger the cancellation.
	 * @param slot The type of effect to process, either {@code BUFF} or {@code DEBUFF}.
	 * @param rate The base chance for the effect to occur.
	 * @param max The maximum number of effects that can be canceled at once.
	 * @return A list of {@code BuffInfo} objects representing the canceled effects.
	 */
	public static List<BuffInfo> calcCancelEffects(Creature creature, Creature target, Skill skill, DispelSlotType slot, int rate, int max)
	{
		final List<BuffInfo> canceled = new ArrayList<>(max);
		switch (slot)
		{
			case BUFF:
			{
				// Resist Modifier.
				final int cancelMagicLvl = skill == null ? creature.getLevel() : skill.getMagicLevel();
				final double vuln = target.getStat().getValue(Stat.CANCEL_VULN, 0);
				final double prof = creature.getStat().getValue(Stat.CANCEL_PROF, 0);
				final double resMod = 1 + (((vuln + prof) * -1) / 100);
				final double finalRate = rate / resMod;
				
				final EffectList effectList = target.getEffectList();
				final List<BuffInfo> buffs = new ArrayList<>(effectList.getBuffs());
				buffs.addAll(effectList.getDances());
				
				for (int i = buffs.size() - 1; i >= 0; i--) // reverse order
				{
					final BuffInfo info = buffs.get(i);
					if (!info.getSkill().canBeStolen() || (!calcCancelSuccess(info, cancelMagicLvl, (int) finalRate, skill)))
					{
						continue;
					}
					
					canceled.add(info);
					if (canceled.size() >= max)
					{
						break;
					}
				}
				break;
			}
			case DEBUFF:
			{
				final List<BuffInfo> debuffs = new ArrayList<>(target.getEffectList().getDebuffs());
				for (int i = debuffs.size() - 1; i >= 0; i--)
				{
					final BuffInfo info = debuffs.get(i);
					if (info.getSkill().isDebuff() && info.getSkill().canBeDispelled() && (Rnd.get(100) <= rate))
					{
						canceled.add(info);
						if (canceled.size() >= max)
						{
							break;
						}
					}
				}
				break;
			}
		}
		
		return canceled;
	}
	
	/**
	 * Calculates the list of buffs that can be stolen from a target.<br>
	 * It checks for active buffs and dances on the {@code Creature}.<br>
	 * Only buffs with stealable skills are included in the result.
	 * @param target The {@code Creature} to check for stealable effects.
	 * @param amount The maximum number of buffs to return.
	 * @return A {@code List} of {@code BuffInfo} objects that can be stolen.
	 */
	public static List<BuffInfo> calcStealEffects(Creature target, int amount)
	{
		final List<BuffInfo> canceled = new ArrayList<>(amount);
		
		final EffectList effectList = target.getEffectList();
		final List<BuffInfo> buffs = new ArrayList<>(effectList.getBuffs());
		buffs.addAll(effectList.getDances());
		
		for (int i = buffs.size() - 1; (i >= 0) && (canceled.size() < amount); i--) // reverse order
		{
			final BuffInfo info = buffs.get(i);
			if (!info.getSkill().canBeStolen())
			{
				continue;
			}
			
			canceled.add(info);
		}
		
		return canceled;
	}
	
	/**
	 * Determines if a skill cancellation succeeds based on various factors.<br>
	 * It calculates the success chance using the provided rate and magic level difference.<br>
	 * The final result is compared against the {@code Skill} minimum and maximum chances.
	 * @param info The {@code BuffInfo} containing the current skill data.
	 * @param cancelMagicLvl The base magic level used for cancellation calculations.
	 * @param rate The base success rate multiplier.
	 * @param skill The {@code Skill} object defining the chance boundaries.
	 * @return {@code true} if the cancellation is successful, {@code false} otherwise.
	 */
	public static boolean calcCancelSuccess(BuffInfo info, int cancelMagicLvl, int rate, Skill skill)
	{
		// Lvl Bonus Modifier.
		final int magicLevel = info.getSkill().getMagicLevel();
		final int chance = (int) (rate * (magicLevel > 0 ? 1 + ((cancelMagicLvl - magicLevel) / 100.) : 1));
		return Rnd.get(100) < Math.clamp(chance, skill.getMinChance(), skill.getMaxChance());
	}
	
	/**
	 * Calculates the duration of an abnormal effect for a specific skill.<br>
	 * It returns -1 if the skill is null, passive, or a toggle.<br>
	 * The duration is adjusted based on servitor status, mastery, and various resistances.
	 * @param caster The {@code Creature} casting the skill.
	 * @param target The {@code Creature} receiving the effect.
	 * @param skill The {@code Skill} being used to calculate the time.
	 * @return The calculated duration as an {@code int}.
	 */
	public static int calcEffectAbnormalTime(Creature caster, Creature target, Skill skill)
	{
		// Only options are without skills.
		if (skill == null)
		{
			return -1;
		}
		
		int time = skill.isPassive() || skill.isToggle() ? -1 : skill.getAbnormalTime();
		
		// An herb buff will affect both master and servitor, but the buff duration will be half of the normal duration.
		// If a servitor is not summoned, the master will receive the full buff duration.
		if ((target != null) && target.isServitor() && skill.isAbnormalInstant())
		{
			time /= 2;
		}
		
		// If the skill is a mastery skill, the effect will last twice the default time.
		if (calcSkillMastery(caster, skill))
		{
			time *= 2;
		}
		
		// Debuffs Duration Affected by Resistances.
		if ((caster != null) && (target != null) && skill.isDebuff() && GeneralConfig.DEBUFF_DURATION_USES_RESISTS && (time > 0))
		{
			final double statMod = skill.getBasicProperty().calcBonus(target);
			final double resMod = calcGeneralTraitBonus(caster, target, skill.getTraitType(), false);
			final double lvlBonusMod = calcLvlBonusMod(caster, target, skill);
			final double elementMod = calcAttributeBonus(caster, target, skill);
			time = (int) Math.ceil(Math.clamp(((time * resMod * lvlBonusMod * elementMod) / statMod), (time * 0.5), time));
		}
		
		return time;
	}
	
	/**
	 * Calculates the success probability of a skill execution.<br>
	 * This method determines if an effect occurs based on various stats and traits.<br>
	 * It handles cases where {@code baseChance} is not a valid number by checking trait bonuses.
	 * @param baseChance The base probability value for the skill.
	 * @param attacker The {@code Creature} performing the action.
	 * @param target The {@code Creature} receiving the action.
	 * @param skill The {@code Skill} being used.
	 * @return {@code true} if the probability check succeeds, {@code false} otherwise.
	 */
	public static boolean calcProbability(double baseChance, Creature attacker, Creature target, Skill skill)
	{
		return Rnd.get(100) < ((((((skill.getMagicLevel() + baseChance) - target.getLevel()) + 30) - target.getINT()) * calcAttributeBonus(attacker, target, skill)) * calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false));
	}
	
	/**
	 * Calculates the amount of karma lost based on experience gained or lost.<br>
	 * This method uses the player level to determine the specific modifier.<br>
	 * It also factors in the global rates configuration.
	 * @param player The {@code Player} object used to check the current level.
	 * @param finalExp The amount of experience received or lost.
	 * @return The total amount of karma to be subtracted from the player.
	 */
	public static int calculateKarmaLost(Player player, long finalExp)
	{
		final double karmaLossMod = KarmaLossData.getInstance().getModifier(player.getLevel());
		if (finalExp > 0) // Received experience.
		{
			return (int) ((Math.abs(finalExp / RatesConfig.RATE_KARMA_LOST) / karmaLossMod) / 30);
		}
		
		return (int) ((Math.abs(finalExp) / karmaLossMod) / 30);
	}
	
	/**
	 * Calculates the amount of karma gained by a player.<br>
	 * The calculation depends on the number of kills and whether the target was a summon.<br>
	 * It applies different multipliers based on specific kill thresholds.
	 * @param pkCount The total number of kills performed.
	 * @param isSummon A boolean indicating if the target was a summon.
	 * @return The final calculated karma gain as an {@code int}.
	 */
	public static int calculateKarmaGain(int pkCount, boolean isSummon)
	{
		int result = 43200;
		if (isSummon)
		{
			result = (int) ((((pkCount * 0.375) + 1) * 60) * 4) - 150;
			if (result > 10800)
			{
				return 10800;
			}
		}
		
		if (pkCount < 99)
		{
			result = (int) ((((pkCount * 0.5) + 1) * 60) * 12);
		}
		else if (pkCount < 180)
		{
			result = (int) ((((pkCount * 0.125) + 37.75) * 60) * 12);
		}
		
		// Karma gained per PK never exceeds the one-time PK maximum.
		return Math.min(result, 43200);
	}
	
	/**
	 * Calculates the damage multiplier based on specific creature traits.<br>
	 * It checks for invulnerability and applies trait bonuses between the attacker and target.<br>
	 * The result is a double value representing the final modifier.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} receiving the attack.
	 * @param traitType The specific {@code TraitType} to evaluate.
	 * @param ignoreResistance A boolean indicating if resistance should be ignored.
	 * @return The calculated damage multiplier as a {@code double}.
	 */
	public static double calcGeneralTraitBonus(Creature attacker, Creature target, TraitType traitType, boolean ignoreResistance)
	{
		if (traitType == TraitType.NONE)
		{
			return 1.0;
		}
		
		if (target.getStat().isInvulnerableTrait(traitType))
		{
			return 0;
		}
		
		switch (traitType.getType())
		{
			case 2:
			{
				if (!attacker.getStat().hasAttackTrait(traitType) || !target.getStat().hasDefenceTrait(traitType))
				{
					return 1.0;
				}
				break;
			}
			case 3:
			{
				if (ignoreResistance)
				{
					return 1.0;
				}
				break;
			}
			default:
			{
				return 1.0;
			}
		}
		
		final double result = (attacker.getStat().getAttackTrait(traitType) - target.getStat().getDefenceTrait(traitType)) + 1.0;
		return Math.clamp(result, 0.05, 2.0);
	}
	
	/**
	 * Calculates the weapon trait bonus based on the defender's traits.<br>
	 * This method determines how much damage is mitigated by a specific defense trait.<br>
	 * It returns a value between 0.22 and 1.0.
	 * @param attacker The {@code Creature} performing the attack.
	 * @param target The {@code Creature} receiving the attack.
	 * @return The calculated weapon trait bonus as a {@code double}.
	 */
	public static double calcWeaponTraitBonus(Creature attacker, Creature target)
	{
		final TraitType type = attacker.getAttackType().getTraitType();
		final double result = target.getStat().getDefenceTrait(type) - 1.0;
		return 1.0 - result;
	}
	
	/**
	 * Calculates the attack trait bonus between two creatures.<br>
	 * This method considers weapon traits and general weakness bonuses.<br>
	 * It ensures the final result is at least {@code 0.05}.
	 * @param attacker The creature performing the attack.
	 * @param target The creature receiving the attack.
	 * @return The calculated trait bonus as a double.
	 */
	public static double calcAttackTraitBonus(Creature attacker, Creature target)
	{
		final double weaponTraitBonus = calcWeaponTraitBonus(attacker, target);
		if (weaponTraitBonus == 0)
		{
			return 0;
		}
		
		double weaknessBonus = 1.0;
		for (TraitType traitType : TraitType.values())
		{
			if (traitType.getType() == 2)
			{
				weaknessBonus *= calcGeneralTraitBonus(attacker, target, traitType, true);
				if (weaknessBonus == 0)
				{
					return 0;
				}
			}
		}
		
		return Math.clamp((weaponTraitBonus * weaknessBonus), 0.05, 2.0);
	}
	
	/**
	 * Calculates the time interval between consecutive attacks.<br>
	 * This method uses the {@code attackSpeed} to determine the delay.<br>
	 * The result is clamped to a minimum value of {@code 50}.
	 * @param attackSpeed The speed at which an entity performs attacks.
	 * @return The calculated time between attacks as an {@code int}.
	 */
	public static int calculateTimeBetweenAttacks(double attackSpeed)
	{
		// Measured Nov 2015 by Nik. Formula: atk.spd/500 = hits per second.
		return Math.max(50, (int) (500000 / attackSpeed));
	}
	
	/**
	 * Calculates the time required to land a hit based on weapon mechanics.<br>
	 * This method applies specific multipliers for different {@code WeaponType} categories.<br>
	 * It accounts for whether the attack is {@code twoHanded} or a {@code secondHit}.
	 * @param totalAttackTime The base time of the attack.
	 * @param attackType The type of weapon being used.
	 * @param twoHanded Whether the weapon is held with two hands.
	 * @param secondHit Whether this is the second hit in a sequence.
	 * @return The calculated time to hit as an {@code int}.
	 */
	public static int calculateTimeToHit(int totalAttackTime, WeaponType attackType, boolean twoHanded, boolean secondHit)
	{
		// Gracia Final Retail confirmed:
		// The time to damage for one-handed attacks is TotalBasicAttackTime * 0.644, two-handed single hits are TotalBasicAttackTime * 0.735, two-handed double hits are TotalBasicAttackTime * 0.2726 and TotalBasicAttackTime * 0.6, and bow or crossbow attacks are TotalBasicAttackTime * 0.978.
		
		// Measured July 2016 by Nik.
		// Due to retail packet delay, we are unable to gather too accurate results. Therefore the below formulas are based on original Gracia Final values.
		// Any original values that appear higher than tested have been replaced with the tested values, because even with packet delay it is obvious they are wrong.
		// All other original values are compared with the test results and differences are considered to be too insignificant and mostly caused due to packet delay.
		switch (attackType)
		{
			case BOW:
			case CROSSBOW:
			{
				return (int) (totalAttackTime * 0.95);
			}
			case DUALDAGGER:
			case DUAL:
			case DUALFIST:
			{
				if (secondHit)
				{
					return (int) (totalAttackTime * 0.6);
				}
				
				return (int) (totalAttackTime * 0.2726);
			}
			default:
			{
				if (twoHanded)
				{
					return (int) (totalAttackTime * 0.735);
				}
				
				return (int) (totalAttackTime * 0.644);
			}
		}
	}
	
	/**
	 * Calculates the reuse time for a ranged weapon attack.<br>
	 * This method returns {@code 0} if no weapon is provided or if the weapon is not of a ranged type.<br>
	 * The result is based on the weapon delay and the creature's attack speed stat.
	 * @param creature The {@code Creature} performing the action.
	 * @param weapon The {@code Weapon} being used for the attack.
	 * @return The calculated reuse time in milliseconds.
	 */
	public static int calculateReuseTime(Creature creature, Weapon weapon)
	{
		if (weapon == null)
		{
			return 0;
		}
		
		final WeaponType defaultAttackType = weapon.getItemType();
		final Transform transform = creature.getTransformation();
		final WeaponType weaponType = transform == null ? defaultAttackType : transform.getBaseAttackType(creature, defaultAttackType);
		
		// Only ranged weapons should continue for now.
		if (!weaponType.isRanged())
		{
			return 0;
		}
		
		return (int) ((weapon.getReuseDelay() * 333) / creature.getStat().getPAtkSpd());
	}
}
