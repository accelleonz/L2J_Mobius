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
package events.IceAndFlame;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;

import org.l2jmobius.gameserver.entity.Location;
import org.l2jmobius.gameserver.entity.World;
import org.l2jmobius.gameserver.entity.actor.Npc;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.item.holders.ItemHolder;
import org.l2jmobius.gameserver.mechanics.events.EventType;
import org.l2jmobius.gameserver.mechanics.events.ListenerRegisterType;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterEvent;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterType;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.player.OnPlayerLogin;
import org.l2jmobius.gameserver.mechanics.script.LongTimeEvent;
import org.l2jmobius.gameserver.mechanics.skill.Skill;
import org.l2jmobius.gameserver.mechanics.skill.enums.SkillFinishType;
import org.l2jmobius.gameserver.mechanics.skill.holders.SkillHolder;
import org.l2jmobius.gameserver.mechanics.variables.AccountVariables;
import org.l2jmobius.gameserver.network.NpcStringId;
import org.l2jmobius.gameserver.network.enums.ChatType;
import org.l2jmobius.gameserver.network.serverpackets.ExShowScreenMessage;
import org.l2jmobius.gameserver.network.serverpackets.MagicSkillUse;

/**
 * Ice and Flame event.<br>
 * The Arbiter Baluan appears on the Baluan Battleground every hour and leaves after 20 minutes.<br>
 * Players collect contribution points with their damage, pass three quizzes and trade the certificate of the battle with Noah.
 * @author GuruGel, Mobius
 */
public class IceAndFlame extends LongTimeEvent
{
	// NPCs
	private static final int NOAH = 34645;
	private static final int BALUAN = 29437;
	private static final int ICE_ANSWER_NPC = 29438;
	private static final int FIRE_ANSWER_NPC = 29439;
	
	// Skills
	private static final SkillHolder FIRE_WAVE = new SkillHolder(62348, 1);
	private static final SkillHolder ICE_WAVE = new SkillHolder(62349, 1);
	private static final SkillHolder FIRE_JUDGMENT = new SkillHolder(62350, 1);
	private static final SkillHolder ICE_JUDGMENT = new SkillHolder(62351, 1);
	private static final SkillHolder FIRE_ZONE = new SkillHolder(62352, 1);
	private static final SkillHolder ICE_ZONE = new SkillHolder(62353, 1);
	private static final SkillHolder FIRE_ANSWER = new SkillHolder(62354, 1);
	private static final SkillHolder ICE_ANSWER = new SkillHolder(62355, 1);
	private static final SkillHolder INVINCIBILITY = new SkillHolder(62357, 1);
	private static final SkillHolder ADVENT = new SkillHolder(62360, 1);
	
	// Items
	private static final int CERTIFICATE = 83630;
	private static final int BALUAN_CORE = 83631;
	private static final int SUPPLY_PACK = 83632;
	private static final ItemHolder[] CRAFTS =
	{
		new ItemHolder(82599, 1), // Cara's Talisman Pack
		new ItemHolder(83008, 1), // C-grade Relic Ticket - 1-time
		new ItemHolder(83006, 1), // Relic Summon Coupon - 11-time
		new ItemHolder(81887, 8), // Rune Stone
		new ItemHolder(82345, 120), // Tales of Aden
		new ItemHolder(83576, 80), // Experienced Wanderer's Tales
		new ItemHolder(82903, 20), // Solaris
		new ItemHolder(81215, 200), // Aether
		new ItemHolder(SUPPLY_PACK, 1) // Arbiter's Supply Pack
	};
	
	// Locations
	private static final Location BALUAN_LOC = new Location(169948, -136416, -3384);
	
	// Times
	private static final int SPAWN_INTERVAL = 3600000; // 1 hour
	private static final int BATTLE_TIME = 1200000; // 20 minutes
	private static final int WAVE_INTERVAL = 8000;
	private static final int WAVE_CAST_TIME = 3000;
	private static final int CHECK_INTERVAL = 1000;
	private static final int JUDGMENT_CAST_TIME = 7000;
	private static final int JUDGMENT_START = 10500;
	private static final int ANSWER_TIME = 13000;
	private static final int QUIZ_TIME = JUDGMENT_START + JUDGMENT_CAST_TIME;
	private static final int DAILY_RESET_MINUTES = 390; // 06:30
	
	// Quiz
	private static final double[] QUIZ_HP_RATES =
	{
		0.75,
		0.35,
		0.10
	};
	private static final int TRUE_STATEMENTS = 3000445;
	private static final int FALSE_STATEMENTS = 3000461;
	private static final int STATEMENT_COUNT = 16;
	private static final int ANSWER_DISTANCE = 600;
	private static final int ANSWER_RANGE = 500;
	
	// Misc
	private static final String DAILY_VAR = "ICE_AND_FLAME_DAILY"; // Day of the last certificate trade.
	private static final String CRAFT_VAR = "ICE_AND_FLAME_CRAFT_"; // Start date of the event the product was made in.
	private static final int MIN_LEVEL = 105;
	private static final int DAMAGE_LIMIT = 222222;
	private static final int REQUIRED_CONTRIBUTION = 15356750;
	private static final int BATTLE_RANGE = 3000;
	
	private final Map<Integer, Long> _contributions = new ConcurrentHashMap<>();
	private volatile Npc _baluan;
	private volatile Npc _iceAnswer;
	private volatile Npc _fireAnswer;
	private volatile Skill _wave;
	private volatile boolean _quizActive;
	private volatile boolean _statementTrue;
	private volatile int _quizCount;
	
	private IceAndFlame()
	{
		addStartNpc(NOAH);
		addFirstTalkId(NOAH);
		addTalkId(NOAH);
		addAttackId(BALUAN);
		addKillId(BALUAN);
		addVariableToClear(DAILY_VAR);
	}
	
	@Override
	protected void startEvent()
	{
		super.startEvent();
		
		startScriptTimer("SPAWN", SPAWN_INTERVAL - (System.currentTimeMillis() % SPAWN_INTERVAL), SPAWN_INTERVAL, null, null);
		for (Player player : World.getPlayers())
		{
			giveAdvent(player);
		}
	}
	
	@Override
	protected void stopEvent()
	{
		super.stopEvent();
		cancelScriptTimers("SPAWN");
		removeBaluan();
		for (Player player : World.getPlayers())
		{
			player.stopSkillEffects(SkillFinishType.REMOVED, ADVENT.getSkillId());
		}
	}
	
	@Override
	public void onTimerEvent(String event, Npc npc, Player player)
	{
		if (event.equals("SPAWN"))
		{
			spawnBaluan();
			return;
		}
		
		// Timers of a battle that ended.
		if ((npc == null) || (npc != _baluan) || npc.isDead())
		{
			return;
		}
		
		switch (event)
		{
			case "DESPAWN":
			{
				npc.broadcastPacket(new ExShowScreenMessage(NpcStringId.THE_ARBITER_BALUAN_HAS_DISAPPEARED, ExShowScreenMessage.TOP_CENTER, 5000, true));
				removeBaluan();
				break;
			}
			case "CHECK":
			{
				// A boss that nobody attacks recovers and the battle starts over.
				if (!_quizActive && (npc.getCurrentHp() >= npc.getMaxHp()))
				{
					_contributions.clear();
					_quizCount = 0;
				}
				else
				{
					_contributions.keySet().removeIf(objectId -> !isInBattle(npc, World.getPlayer(objectId)));
				}
				break;
			}
			case "WAVE":
			{
				castWave(npc);
				break;
			}
			case "WAVE_HIT":
			{
				hitWave(npc);
				break;
			}
			case "JUDGMENT":
			{
				npc.broadcastPacket(new MagicSkillUse(npc, npc, (_statementTrue ? ICE_JUDGMENT : FIRE_JUDGMENT).getSkillId(), 1, JUDGMENT_CAST_TIME, 0));
				break;
			}
			case "ANSWER":
			{
				giveAnswer(_iceAnswer, ICE_ANSWER.getSkill());
				giveAnswer(_fireAnswer, FIRE_ANSWER.getSkill());
				npc.broadcastPacket(new ExShowScreenMessage(_statementTrue ? NpcStringId.CORRECT_ANSWER_O_IT_IS_TIME_FOR_THE_ICY_JUDGMENT : NpcStringId.CORRECT_ANSWER_X_IT_IS_TIME_FOR_THE_FIRE_STORM, ExShowScreenMessage.TOP_CENTER, QUIZ_TIME - ANSWER_TIME, true));
				break;
			}
			case "QUIZ_END":
			{
				endQuiz(npc);
				break;
			}
			default:
			{
				break;
			}
		}
	}
	
	@Override
	public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon)
	{
		if (_quizActive || (npc != _baluan))
		{
			return;
		}
		
		_contributions.merge(attacker.getObjectId(), (long) Math.min(damage, DAMAGE_LIMIT), Long::sum);
		if (isQuizTime(npc))
		{
			startQuiz(npc);
		}
	}
	
	@Override
	public void onKill(Npc npc, Player killer, boolean isSummon)
	{
		if (npc != _baluan)
		{
			return;
		}
		
		for (Entry<Integer, Long> entry : _contributions.entrySet())
		{
			final Player player = World.getPlayer(entry.getKey());
			if ((entry.getValue() >= REQUIRED_CONTRIBUTION) && isInBattle(npc, player) && (player.getLevel() >= MIN_LEVEL) && !hasTradedToday(player) && !hasQuestItems(player, CERTIFICATE))
			{
				giveItems(player, CERTIFICATE, 1);
			}
		}
		
		endBattle();
	}
	
	@Override
	public String onFirstTalk(Npc npc, Player player)
	{
		if (isEventPeriod())
		{
			giveAdvent(player);
		}
		
		return "34645.htm";
	}
	
	@Override
	public String onEvent(String event, Npc npc, Player player)
	{
		if (!isEventPeriod() || (npc == null) || (npc.getId() != NOAH))
		{
			return null;
		}
		
		if (player.getLevel() < MIN_LEVEL)
		{
			return "34645-level.htm";
		}
		
		switch (event)
		{
			case "34645.htm":
			case "34645-battle.htm":
			case "34645-craft.htm":
			{
				return event;
			}
			case "teleport":
			{
				if (!player.isAlikeDead() && !player.isCombatFlagEquipped())
				{
					player.teleToLocation(BALUAN_LOC, true);
				}
				
				return null;
			}
			case "reward":
			{
				return tradeCertificate(player);
			}
			default:
			{
				for (ItemHolder product : CRAFTS)
				{
					if (event.equals("craft_" + product.getId()))
					{
						return craft(player, product);
					}
				}
				
				return null;
			}
		}
	}
	
	/**
	 * Gives Baluan's Advent to a player who enters the game, or removes it when the event is over.
	 * @param event The player login event.
	 */
	@RegisterEvent(EventType.ON_PLAYER_LOGIN)
	@RegisterType(ListenerRegisterType.GLOBAL_PLAYERS)
	public void onPlayerLogin(OnPlayerLogin event)
	{
		final Player player = event.getPlayer();
		if (isEventPeriod())
		{
			giveAdvent(player);
		}
		else
		{
			player.stopSkillEffects(SkillFinishType.REMOVED, ADVENT.getSkillId());
		}
	}
	
	private void giveAdvent(Player player)
	{
		if ((player.getLevel() >= MIN_LEVEL) && !player.isAffectedBySkill(ADVENT.getSkillId()))
		{
			ADVENT.getSkill().applyEffects(player, player);
		}
	}
	
	private synchronized void spawnBaluan()
	{
		if (!isEventPeriod())
		{
			return;
		}
		
		_contributions.clear();
		_quizActive = false;
		_quizCount = 0;
		
		final Npc baluan = addSpawn(BALUAN, BALUAN_LOC);
		_baluan = baluan;
		baluan.broadcastPacket(new ExShowScreenMessage(NpcStringId.THE_ARBITER_BALUAN_HAS_APPEARED, ExShowScreenMessage.TOP_CENTER, 5000, true));
		startScriptTimer("DESPAWN", BATTLE_TIME, baluan, null);
		startScriptTimer("CHECK", CHECK_INTERVAL, baluan, null, true);
		startScriptTimer("WAVE", WAVE_INTERVAL, baluan, null, true);
	}
	
	private synchronized void removeBaluan()
	{
		final Npc baluan = _baluan;
		if (baluan != null)
		{
			endBattle();
			baluan.deleteMe();
		}
	}
	
	private void endBattle()
	{
		_baluan = null;
		cancelScriptTimers("DESPAWN");
		cancelScriptTimers("CHECK");
		cancelScriptTimers("WAVE");
		_contributions.clear();
	}
	
	/**
	 * Checks if a player still takes part in the battle.<br>
	 * The contribution is lost when the player dies, leaves the game or goes too far from Baluan.
	 * @param baluan The boss.
	 * @param player The {@code Player}, or {@code null} when offline.
	 * @return {@code true} while the contribution counts.
	 */
	private boolean isInBattle(Npc baluan, Player player)
	{
		return (player != null) && !player.isDead() && player.isInsideRadius3D(baluan, BATTLE_RANGE);
	}
	
	private boolean isQuizTime(Npc baluan)
	{
		return (_quizCount < QUIZ_HP_RATES.length) && (baluan.getCurrentHp() <= (baluan.getMaxHp() * QUIZ_HP_RATES[_quizCount]));
	}
	
	/**
	 * Makes Baluan stand still while he casts, or lets him fight again.
	 * @param baluan The boss.
	 * @param value {@code true} to hold him.
	 */
	private void setHeld(Npc baluan, boolean value)
	{
		baluan.disableCoreAI(value);
		baluan.setImmobilized(value);
		if (value)
		{
			baluan.abortCast();
			baluan.stopMove(null);
		}
	}
	
	private synchronized void castWave(Npc baluan)
	{
		if (_quizActive || _contributions.isEmpty())
		{
			return;
		}
		
		_wave = (getRandomBoolean() ? FIRE_WAVE : ICE_WAVE).getSkill();
		setHeld(baluan, true);
		baluan.broadcastPacket(new MagicSkillUse(baluan, baluan, _wave.getId(), 1, WAVE_CAST_TIME, 0));
		startScriptTimer("WAVE_HIT", WAVE_CAST_TIME, baluan, null);
	}
	
	/**
	 * Hits the targets in front of Baluan. Each player hit loses 90% of the contribution.
	 * @param baluan The boss.
	 */
	private synchronized void hitWave(Npc baluan)
	{
		// A quiz that started in the meantime cancels the wave and holds Baluan.
		if (_quizActive)
		{
			return;
		}
		
		final Skill wave = _wave;
		final ExShowScreenMessage message = new ExShowScreenMessage(NpcStringId.ON_RECEIVING_DAMAGE_FROM_THE_SKILL_THE_ACCUMULATED_DAMAGE_IS_REDUCED_BY_90, ExShowScreenMessage.TOP_CENTER, 3000, true);
		wave.forEachTargetAffected(baluan, baluan, target ->
		{
			wave.applyEffects(baluan, target.asCreature());
			if (target.isPlayer() && (_contributions.computeIfPresent(target.getObjectId(), (_, contribution) -> contribution / 10) != null))
			{
				target.asPlayer().sendPacket(message);
			}
		});
		
		setHeld(baluan, false);
	}
	
	/**
	 * Makes Baluan invincible, shows a true or false statement and opens the two answer zones.
	 * @param baluan The boss.
	 */
	private synchronized void startQuiz(Npc baluan)
	{
		// Hits arrive in parallel, only the first one starts the quiz.
		if (_quizActive || baluan.isDead() || !isQuizTime(baluan))
		{
			return;
		}
		
		_quizActive = true;
		_statementTrue = getRandomBoolean();
		setHeld(baluan, true);
		INVINCIBILITY.getSkill().applyEffects(baluan, baluan);
		_quizCount++;
		
		_iceAnswer = spawnAnswer(ICE_ANSWER_NPC, ICE_ZONE, baluan, -ANSWER_DISTANCE, "O: the statement is true.");
		_fireAnswer = spawnAnswer(FIRE_ANSWER_NPC, FIRE_ZONE, baluan, ANSWER_DISTANCE, "X: the statement is false.");
		baluan.broadcastSay(ChatType.NPC_SHOUT, NpcStringId.STAND_INSIDE_THE_CIRCLE_CORRESPONDING_TO_THE_CORRECT_ANSWER_IF_YOU_ARE_WRONG_THE_ACCUMULATED_DAMAGE_WILL_BE_RESET);
		baluan.broadcastPacket(new ExShowScreenMessage(NpcStringId.getNpcStringId((_statementTrue ? TRUE_STATEMENTS : FALSE_STATEMENTS) + getRandom(STATEMENT_COUNT)), ExShowScreenMessage.TOP_CENTER, ANSWER_TIME, true));
		startScriptTimer("JUDGMENT", JUDGMENT_START, baluan, null);
		startScriptTimer("ANSWER", ANSWER_TIME, baluan, null);
		startScriptTimer("QUIZ_END", QUIZ_TIME, baluan, null);
	}
	
	/**
	 * Spawns the NPC of an answer zone. The zone skill shows the ring of ice or the cross of fire on the ground.
	 * @param npcId The NPC to spawn.
	 * @param zone The skill with the ground effect.
	 * @param baluan The boss.
	 * @param offset The distance from Baluan, negative to the west.
	 * @param text The answer the NPC says.
	 * @return The spawned NPC.
	 */
	private Npc spawnAnswer(int npcId, SkillHolder zone, Npc baluan, int offset, String text)
	{
		final Npc answer = addSpawn(npcId, baluan.getX() + offset, baluan.getY(), baluan.getZ(), offset < 0 ? 0 : 32768, false, QUIZ_TIME);
		zone.getSkill().applyEffects(answer, answer);
		answer.disableCoreAI(true);
		answer.setImmobilized(true);
		answer.setInvul(true);
		answer.broadcastSay(ChatType.NPC_GENERAL, text);
		return answer;
	}
	
	private void giveAnswer(Npc answer, Skill skill)
	{
		World.forEachVisibleObjectInRange(answer, Player.class, ANSWER_RANGE, player -> skill.applyEffects(answer, player));
	}
	
	/**
	 * Judges every player around Baluan. Without the correct answer the player is hit and loses the contribution.
	 * @param baluan The boss.
	 */
	private void endQuiz(Npc baluan)
	{
		final Skill judgment = (_statementTrue ? ICE_JUDGMENT : FIRE_JUDGMENT).getSkill();
		final int answerId = (_statementTrue ? ICE_ANSWER : FIRE_ANSWER).getSkillId();
		World.forEachVisibleObjectInRange(baluan, Player.class, BATTLE_RANGE, player ->
		{
			if (!player.isDead() && !player.isAffectedBySkill(answerId))
			{
				_contributions.remove(player.getObjectId());
				judgment.applyEffects(baluan, player);
			}
		});
		
		baluan.stopSkillEffects(SkillFinishType.REMOVED, INVINCIBILITY.getSkillId());
		setHeld(baluan, false);
		_quizActive = false;
	}
	
	private String tradeCertificate(Player player)
	{
		if (hasTradedToday(player))
		{
			return "34645-done.htm";
		}
		
		if (!takeItems(player, CERTIFICATE, 1))
		{
			return "34645-nocertificate.htm";
		}
		
		player.getVariables().set(DAILY_VAR, getEventDay());
		giveItems(player, BALUAN_CORE, 1);
		return "34645-reward.htm";
	}
	
	private boolean hasTradedToday(Player player)
	{
		return player.getVariables().getLong(DAILY_VAR, 0) == getEventDay();
	}
	
	/**
	 * Retrieves the current event day, which starts at 06:30.
	 * @return The day number.
	 */
	private long getEventDay()
	{
		return LocalDateTime.now().minusMinutes(DAILY_RESET_MINUTES).toLocalDate().toEpochDay();
	}
	
	/**
	 * Makes a product from one of Baluan's cores. Only the supply pack has no limit, the others are made once per account.
	 * @param player The {@code Player} who crafts.
	 * @param product The product to make.
	 * @return The dialog with the result.
	 */
	private String craft(Player player, ItemHolder product)
	{
		final int productId = product.getId();
		final boolean limited = productId != SUPPLY_PACK;
		final String variable = CRAFT_VAR + productId;
		final long eventStart = getStartDate().getTime();
		final AccountVariables variables = player.getAccountVariables();
		if (limited && (variables.getLong(variable, 0) == eventStart))
		{
			return "34645-limit.htm";
		}
		
		if (!takeItems(player, BALUAN_CORE, 1))
		{
			return "34645-nocore.htm";
		}
		
		if (limited)
		{
			variables.set(variable, eventStart);
			variables.storeMe();
		}
		
		giveItems(player, productId, product.getCount());
		return "34645-crafted.htm";
	}
	
	public static void main(String[] args)
	{
		new IceAndFlame();
	}
}
