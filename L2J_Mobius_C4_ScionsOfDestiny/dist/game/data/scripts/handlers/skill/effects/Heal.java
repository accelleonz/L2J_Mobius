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
package handlers.skill.effects;

import org.l2jmobius.gameserver.config.custom.ClassBalanceConfig;
import org.l2jmobius.gameserver.entity.actor.Creature;
import org.l2jmobius.gameserver.entity.item.enums.ShotType;
import org.l2jmobius.gameserver.entity.item.instance.Item;
import org.l2jmobius.gameserver.mechanics.effects.AbstractEffect;
import org.l2jmobius.gameserver.mechanics.effects.EffectType;
import org.l2jmobius.gameserver.mechanics.skill.Skill;
import org.l2jmobius.gameserver.mechanics.stats.Stat;
import org.l2jmobius.gameserver.network.SystemMessageId;
import org.l2jmobius.gameserver.network.serverpackets.SystemMessage;
import org.l2jmobius.gameserver.util.StatSet;

/**
 * This class handles the logic for a healing effect.<br>
 * It applies health restoration to a {@code Creature} when triggered by a skill.<br>
 * It serves as an implementation of {@code AbstractEffect}.
 * @author UnAfraid, RootShell
 */
public class Heal extends AbstractEffect
{
	private final double _power;
	
	/**
	 * Creates a new {@code Heal} effect.<br>
	 * This constructor initializes the healing logic with specific conditions and stats.<br>
	 * It retrieves the power value from the provided parameters.
	 * @param params The {@code StatSet} containing the configuration values for this effect.
	 */
	public Heal(StatSet params)
	{
		_power = params.getDouble("power", 0);
	}
	
	/**
	 * Retrieves the type of effect associated with this instance.<br>
	 * This method returns a constant value from {@code EffectType}.
	 * @return The {@code EffectType} for this heal effect.
	 */
	@Override
	public EffectType getEffectType()
	{
		return EffectType.HEAL;
	}
	
	/**
	 * Checks if the effect occurs instantly.<br>
	 * This method always returns {@code true}.
	 * @return {@code true} if the effect is instant.
	 */
	@Override
	public boolean isInstant()
	{
		return true;
	}
	
	/**
	 * This method handles the logic when a heal effect begins.<br>
	 * It calculates the healing amount based on various factors like skill type and attacker stats.<br>
	 * The final health value is updated for the target creature.
	 * @param effector The {@code Creature} who cast the skill.
	 * @param effected The {@code Creature} receiving the heal effect.
	 * @param skill The {@code Skill} being executed.
	 * @param item The {@code Item} used in the action, if any.
	 */
	@Override
	public void instant(Creature effector, Creature effected, Skill skill, Item item)
	{
		if ((effected == null) || effected.isDead() || effected.isDoor() || effected.isInvul())
		{
			return;
		}
		
		double amount = _power;
		double staticShotBonus = 0;
		int mAtkMul = 1;
		final boolean sps = skill.isMagic() && effector.isChargedShot(ShotType.SPIRITSHOTS);
		final boolean bss = skill.isMagic() && effector.isChargedShot(ShotType.BLESSED_SPIRITSHOTS);
		
		// Player mage or summon using Spiritshots.
		if ((sps || bss) && ((effector.isPlayer() && effector.asPlayer().isMageClass()) || effector.isSummon()))
		{
			staticShotBonus = skill.getMpConsume();
			mAtkMul = bss ? 4 : 2;
			staticShotBonus *= bss ? 2.4 : 1.0;
		}
		else if ((sps || bss) && effector.isNpc()) // NPC using Spiritshots.
		{
			staticShotBonus = 2.4 * skill.getMpConsume();
			mAtkMul = 4;
		}
		else
		{
			mAtkMul = bss ? mAtkMul * 4 : mAtkMul + 1;
		}
		
		if (!skill.isStatic())
		{
			amount += staticShotBonus + Math.sqrt(mAtkMul * effector.getMAtk(effector, null));
			amount = effected.getStat().getValue(Stat.HEAL_EFFECT, amount);
			
			if (effector.isPlayable() && (skill.getItemConsumeCount() <= 0))
			{
				amount *= ClassBalanceConfig.PLAYER_HEALING_SKILL_MULTIPLIERS[effector.asPlayer().getPlayerClass().getId()];
			}
		}
		
		// Prevent overheal and negative amount.
		final double currentHp = effected.getCurrentHp();
		amount = Math.max(Math.min(amount, effected.getMaxRecoverableHp() - currentHp), 0);
		if (amount != 0)
		{
			effected.setCurrentHp(amount + currentHp);
		}
		
		if (effected.isPlayer())
		{
			if (skill.getId() == 4051)
			{
				effected.sendPacket(SystemMessageId.REJUVENATING_HP);
			}
			else
			{
				if (effector.isPlayer() && (effector != effected))
				{
					final SystemMessage sm = new SystemMessage(SystemMessageId.S2_S_HP_HAS_BEEN_RESTORED_BY_S1);
					sm.addString(effector.getName());
					sm.addInt((int) amount);
					effected.sendPacket(sm);
				}
				else
				{
					final SystemMessage sm = new SystemMessage(SystemMessageId.S1_HPS_HAVE_BEEN_RESTORED);
					sm.addInt((int) amount);
					effected.sendPacket(sm);
				}
			}
		}
	}
}
