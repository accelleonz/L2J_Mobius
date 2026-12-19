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
package org.l2jmobius.gameserver.managers;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.l2jmobius.commons.util.Rnd;
import org.l2jmobius.gameserver.config.MagicLampConfig;
import org.l2jmobius.gameserver.data.enums.LampType;
import org.l2jmobius.gameserver.data.holders.MagicLampDataHolder;
import org.l2jmobius.gameserver.data.holders.MagicLampHolder;
import org.l2jmobius.gameserver.data.xml.MagicLampData;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.mechanics.skill.CommonSkill;
import org.l2jmobius.gameserver.mechanics.skill.Skill;
import org.l2jmobius.gameserver.mechanics.stats.Stat;
import org.l2jmobius.gameserver.network.serverpackets.magiclamp.ExMagicLampInfo;
import org.l2jmobius.gameserver.network.serverpackets.magiclamp.ExMagicLampResult;

/**
 * Manages the logic and data for the {@code MagicLamp} system.<br>
 * It handles interactions between players and magic lamps, including processing results and rewards.
 * @author Serenitty
 */
public class MagicLampManager
{
	private static final List<MagicLampDataHolder> REWARDS = MagicLampData.getInstance().getLamps();
	private static final int REWARD_COUNT = 1;
	
	/**
	 * Creates a new instance of the {@code MagicLampManager}.<br>
	 * This constructor initializes the manager to handle magic lamp mechanics.
	 */
	public MagicLampManager()
	{
	}
	
	/**
	 * Processes the magic lamp reward for a specific player.<br>
	 * This method checks the {@code REWARDS} list to find a valid lamp based on the player's level.<br>
	 * It grants experience, skill points, and sends relevant packets to the {@code Player}.
	 * @param player The {@code Player} who is using the magic lamp.
	 */
	public void useMagicLamp(Player player)
	{
		if (REWARDS.isEmpty())
		{
			return;
		}
		
		final Map<LampType, MagicLampHolder> rewards = new EnumMap<>(LampType.class);
		int count = 0;
		while (count == 0) // There should be at least one Magic Lamp reward.
		{
			double chance = Rnd.get(100d); // One roll for all lamps, their chances add up to 100.
			for (MagicLampDataHolder lamp : REWARDS)
			{
				final int playerLevel = player.getLevel();
				if ((lamp.getFromLevel() <= playerLevel) && (playerLevel <= lamp.getToLevel()))
				{
					chance -= lamp.getChance();
					if (chance < 0)
					{
						rewards.computeIfAbsent(lamp.getType(), _ -> new MagicLampHolder(lamp)).inc();
						if (++count >= REWARD_COUNT)
						{
							break;
						}
					}
				}
			}
		}
		
		rewards.values().forEach(lamp ->
		{
			final int exp = (int) lamp.getExp();
			final int sp = (int) lamp.getSp();
			player.addExpAndSp(exp, sp);
			
			final LampType lampType = lamp.getType();
			player.sendPacket(new ExMagicLampResult(exp, lampType.getGrade()));
			player.sendPacket(new ExMagicLampInfo(player));
			manageSkill(player, lampType);
		});
	}
	
	/**
	 * Adds experience to a player's magic lamp based on the defeated mob.<br>
	 * This method calculates the contribution percentage and level multipliers.<br>
	 * It also checks if the player has reached the maximum lamp experience level.
	 * @param player The {@code Player} receiving the experience.
	 * @param exp The base amount of experience to contribute.
	 * @param mobLevel The level of the defeated monster.
	 * @param rateModifiers Whether to apply additional experience rate modifiers.
	 */
	public void addLampExp(Player player, double exp, int mobLevel, boolean rateModifiers)
	{
		if (!MagicLampConfig.ENABLE_MAGIC_LAMP)
		{
			return;
		}
		
		final int playerLevel = player.getLevel();
		final int levelDifference = mobLevel - playerLevel;
		final double baseContributionPercentage;
		if (playerLevel < 20)
		{
			baseContributionPercentage = 0.4; // 4% for players below level 20.
		}
		else if (playerLevel < 40)
		{
			baseContributionPercentage = 0.3; // 3% for players between 20 and 39.
		}
		else if (playerLevel < 60)
		{
			baseContributionPercentage = 0.2; // 2% for players between 40 and 59.
		}
		else if (playerLevel <= 70)
		{
			baseContributionPercentage = 0.15; // 1.5% for players between 60 and 70.
		}
		else if (playerLevel <= 85)
		{
			baseContributionPercentage = 0.1; // 1% for players between 71 and 85.
		}
		else
		{
			baseContributionPercentage = 0.08; // 0.8% for players above level 85.
		}
		
		double levelMultiplier = 1.0;
		if (levelDifference > 0)
		{
			levelMultiplier += levelDifference * 0.1;
		}
		else if (levelDifference < 0)
		{
			int absoluteDifference = Math.abs(levelDifference);
			double penalty = absoluteDifference * 0.2;
			levelMultiplier = Math.max(0.0, levelMultiplier - penalty);
		}
		
		final long baseLampExp = (long) (MagicLampConfig.MAGIC_LAMP_MAX_LEVEL_EXP * baseContributionPercentage);
		final long lampExp = (long) ((Math.max(exp, baseLampExp) * levelMultiplier * player.getStat().getExpBonusMultiplier()) * (rateModifiers ? (MagicLampConfig.MAGIC_LAMP_CHARGE_RATE * player.getStat().getMul(Stat.MAGIC_LAMP_EXP_RATE, 1)) : 1));
		long totalLampExp = lampExp + player.getLampExp();
		if (totalLampExp >= MagicLampConfig.MAGIC_LAMP_MAX_LEVEL_EXP)
		{
			totalLampExp %= MagicLampConfig.MAGIC_LAMP_MAX_LEVEL_EXP;
			useMagicLamp(player);
		}
		
		// Update the player's lamp XP and send packet.
		player.setLampExp((int) totalLampExp);
		player.sendPacket(new ExMagicLampInfo(player));
	}
	
	/**
	 * Handles the logic for casting a specific lamp skill.<br>
	 * It identifies the correct {@code Skill} based on the provided {@code LampType}.<br>
	 * If a valid skill is found, it interrupts the player's current actions and casts the skill.
	 * @param player The {@code Player} who will perform the action.
	 * @param lampType The type of lamp used to determine which skill to cast.
	 */
	private void manageSkill(Player player, LampType lampType)
	{
		final Skill lampSkill;
		
		switch (lampType)
		{
			case RED:
			{
				lampSkill = CommonSkill.RED_LAMP.getSkill();
				break;
			}
			case PURPLE:
			{
				lampSkill = CommonSkill.PURPLE_LAMP.getSkill();
				break;
			}
			case BLUE:
			{
				lampSkill = CommonSkill.BLUE_LAMP.getSkill();
				break;
			}
			case GREEN:
			{
				lampSkill = CommonSkill.GREEN_LAMP.getSkill();
				break;
			}
			default:
			{
				lampSkill = null;
				break;
			}
		}
		
		if (lampSkill != null)
		{
			player.breakAttack(); // *TODO Stop Autohunt only for cast a skill?, nope.
			player.breakCast();
			
			player.doCast(lampSkill);
		}
	}
	
	/**
	 * Retrieves the singleton instance of the {@code MagicLampManager}.<br>
	 * This method provides a global access point to the manager.
	 * @return The active {@code MagicLampManager} instance.
	 */
	public static MagicLampManager getInstance()
	{
		return SingletonHolder.INSTANCE;
	}
	
	private static class SingletonHolder
	{
		protected static final MagicLampManager INSTANCE = new MagicLampManager();
	}
}
