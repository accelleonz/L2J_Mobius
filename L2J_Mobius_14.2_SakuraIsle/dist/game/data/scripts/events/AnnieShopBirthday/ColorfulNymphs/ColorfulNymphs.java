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
package events.AnnieShopBirthday.ColorfulNymphs;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import org.l2jmobius.commons.threads.ThreadPool;
import org.l2jmobius.gameserver.data.xml.SkillData;
import org.l2jmobius.gameserver.entity.Location;
import org.l2jmobius.gameserver.entity.World;
import org.l2jmobius.gameserver.entity.actor.Creature;
import org.l2jmobius.gameserver.entity.actor.Npc;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.instancezone.Instance;
import org.l2jmobius.gameserver.entity.item.instance.Item;
import org.l2jmobius.gameserver.managers.InstanceManager;
import org.l2jmobius.gameserver.mechanics.events.EventType;
import org.l2jmobius.gameserver.mechanics.events.ListenerRegisterType;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.creature.OnCreatureDamageReceived;
import org.l2jmobius.gameserver.mechanics.events.returns.DamageReturn;
import org.l2jmobius.gameserver.mechanics.script.Script;
import org.l2jmobius.gameserver.mechanics.skill.Skill;
import org.l2jmobius.gameserver.mechanics.skill.enums.SkillFinishType;
import org.l2jmobius.gameserver.network.NpcStringId;
import org.l2jmobius.gameserver.network.enums.ChatType;
import org.l2jmobius.gameserver.network.serverpackets.ExSendUIEvent;
import org.l2jmobius.gameserver.network.serverpackets.ExShowScreenMessage;
import org.l2jmobius.gameserver.network.serverpackets.MagicSkillUse;
import org.l2jmobius.gameserver.network.serverpackets.NpcHtmlMessage;

/**
 * Colorful Nymphs, the solo instance of the Lineage 2 Birthday event.<br>
 * The player paints green Nymphs yellow and yellow Nymphs red for three minutes.<br>
 * The points are paid as EXP, SP and a buff.
 * @author Notorion
 */
public class ColorfulNymphs extends Script
{
	// NPCs
	private static final int ANNIE = 34815;
	private static final int NYMPH = 19910;
	
	// Items
	private static final int ADENA = 57;
	private static final int FAIRY_BRUSH = 83643;
	private static final int WITCH_BRUSH = 83644;
	
	// Skills
	private static final int YELLOW_SPLASH = 39921;
	private static final int RED_SPLASH = 39922;
	private static final int TAPESTRY = 39923;
	private static final int LEVEL_UP = 62365;
	private static final int BONUS_TIME = 62370;
	private static final int RETURN_CLOCK = 62371;
	private static final int LUCKY_STAR = 62372;
	private static final int SCREEN_LEAVES = 62374;
	private static final int GOLDEN_APPEARANCE = 62375;
	private static final int GARDEN_BUFF = 62376;
	
	// Nymph colors, also the display effects of the NPC
	private static final int GREEN = 1;
	private static final int YELLOW = 2;
	private static final int RED = 3;
	private static final int GOLDEN = 4;
	private static final String[] COLOR_TITLES =
	{
		"Green",
		"Yellow",
		"Red",
		"Golden"
	};
	private static final NpcStringId[] RED_SAYINGS =
	{
		NpcStringId.WHEN_THE_SUN_SETS_MY_TIME_WILL_BE_OVER,
		NpcStringId.WHEN_THE_LAST_LEAF_FALLS_IN_THE_LIGHT_OF_THE_SETTING_SUN_YOU_WILL_HAVE_LUCK_AGAIN,
		NpcStringId.WHEN_THE_LAST_LEAVES_BECOME_RED_A_MIRACLE_WILL_OCCUR
	};
	
	// Garden
	private static final int GARDEN_TEMPLATE_ID = 354;
	private static final Location GARDEN_CENTER = new Location(-77996, 183623, -13186);
	private static final Location PLAYER_SPAWN = new Location(-78063, 182452, -13186, 16384);
	private static final int MIN_LEVEL = 105;
	private static final int NYMPH_COUNT = 7;
	private static final int SPAWN_RADIUS = 300;
	private static final int SPAWN_DISTANCE = 100;
	
	// Times in milliseconds
	private static final int WATCH_INTERVAL = 1000;
	private static final int INTRO_DELAY = 7000;
	private static final int PAINT_TIME = 180000;
	private static final int REWARD_TIME = 59000;
	private static final int REWARDED_TIME = 7000;
	private static final int ABSENCE_TIME = 60000;
	private static final int NYMPH_RESPAWN = 5000;
	private static final int NYMPH_TIME = 10000;
	private static final int RED_NYMPH_TIME = 4000;
	private static final int GOLDEN_NYMPH_TIME = 7000;
	private static final int WRONG_PAINT_TIME = 5000;
	private static final int STAR_TIME = 5000;
	private static final int CLOCK_DELAY = 3000;
	private static final int CLOCK_TIME = 7000;
	private static final int RED_ADENA_DELAY = 2000;
	private static final int HIT_INTERVAL = 200;
	private static final int MESSAGE_TIME = 5000;
	
	// Intro messages with their times
	private static final NpcStringId[] INTRO_MESSAGES =
	{
		NpcStringId.WELCOME_TO_THE_NYMPH_GARDEN,
		NpcStringId.EQUIP_THE_BRUSH_AND_PAINT_NYMPHS_IN_RIGHT_COLORS,
		NpcStringId.THE_GREEN_NYMPH_SHOULD_BE_PAINTED_YELLOW_AND_THE_YELLOW_NYMPH_RED_IF_YOU_ARE_LUCKY_YOU_WILL_MEET_THE_GOLDEN_NYMPH
	};
	private static final int[] INTRO_TIMES =
	{
		4000,
		6000,
		6000
	};
	
	// Chances in percent
	private static final int YELLOW_SPAWN_CHANCE = 15;
	private static final int PAINT_CHANCE = 95;
	private static final int GOLDEN_CHANCE = 5;
	private static final int STAR_CHANCE = 4;
	private static final int RED_ADENA_CHANCE = 30;
	private static final int PACK_CHANCE = 15;
	
	// Points
	private static final int GREEN_POINTS = 5;
	private static final int YELLOW_POINTS = 20;
	private static final int GOLDEN_POINTS = 20;
	private static final int WRONG_GREEN_POINTS = -5;
	private static final int WRONG_YELLOW_POINTS = -20;
	
	// Rewards
	private static final int ADENA_COUNT = 222222;
	private static final long JACKPOT_COUNT = 10000000000L;
	private static final int JACKPOT_CHANCE = 4; // Out of 10000.
	
	// Crates and packs of green, yellow and red Nymphs
	private static final int[] CRATES =
	{
		83647,
		83648,
		83649
	};
	private static final int[] PACKS =
	{
		83650,
		83651,
		83652
	};
	private static final int[] CRATE_CHANCES =
	{
		10,
		7,
		4
	};
	
	// Buff levels, the level is the index plus one
	private static final int GREEN_TIER_MAX_LEVEL = 5;
	private static final int YELLOW_TIER_MAX_LEVEL = 12;
	private static final int[] LEVEL_POINTS =
	{
		1,
		51,
		101,
		151,
		201,
		301,
		401,
		501,
		601,
		701,
		851,
		1001,
		1151,
		1301,
		1501,
		1701,
		1901,
		2101,
		2301,
		2701
	};
	private static final long[] LEVEL_EXP =
	{
		161693484L,
		202116855L,
		252646069L,
		315807587L,
		394759483L,
		986898708L,
		1644831181L,
		2741385301L,
		4568975502L,
		6527107860L,
		9324439800L,
		18648879600L,
		37297759200L,
		74595518400L,
		76087428768L,
		79891800206L,
		83886390217L,
		88080709728L,
		96888780700L,
		106577658770L
	};
	private static final int[] LEVEL_SP =
	{
		8610,
		10762,
		13453,
		16816,
		21020,
		52550,
		87583,
		145971,
		243285,
		347550,
		496500,
		993000,
		1986000,
		3972000,
		4051440,
		4254012,
		4466713,
		4690048,
		5159053,
		5674958
	};
	
	private final Map<Integer, GardenSession> _sessions = new ConcurrentHashMap<>();
	private final Map<Integer, NymphState> _nymphs = new ConcurrentHashMap<>();
	
	private static class GardenSession
	{
		final int playerId;
		final Instance instance;
		final Location exitLocation;
		final Map<Integer, NymphState> nymphs = new ConcurrentHashMap<>();
		final Queue<Long> respawns = new ArrayDeque<>(NYMPH_COUNT);
		final AtomicBoolean claimed = new AtomicBoolean();
		volatile int points;
		volatile int buffLevel;
		volatile long absentSince; // 0 while the player is inside.
		volatile long paintEnd; // 0 while there is nothing to paint.
		volatile long exitTime; // 0 until the painting ends.
		volatile ScheduledFuture<?> introTask;
		volatile ScheduledFuture<?> watchTask;
		
		GardenSession(int sessionPlayerId, Instance sessionInstance, Location sessionExitLocation)
		{
			playerId = sessionPlayerId;
			instance = sessionInstance;
			exitLocation = sessionExitLocation;
		}
	}
	
	// The mutable fields are guarded by the state itself.
	private static class NymphState
	{
		final Npc npc;
		final GardenSession session;
		int color;
		long expireTime;
		long starEnd;
		long hitTime;
		int hitSkillId;
		boolean locked;
		boolean yellowRewarded;
		
		NymphState(Npc nymph, GardenSession nymphSession)
		{
			npc = nymph;
			session = nymphSession;
		}
	}
	
	private ColorfulNymphs()
	{
		addStartNpc(ANNIE);
		addFirstTalkId(ANNIE);
		addTalkId(ANNIE);
		registerFunction(event -> onNymphDamaged((OnCreatureDamageReceived) event), EventType.ON_CREATURE_DAMAGE_RECEIVED, ListenerRegisterType.NPC, NYMPH);
	}
	
	/**
	 * Opens a garden for the player, or brings the player back to the one left less than a minute ago.
	 * @param player The {@code Player} who asked Annie to enter.
	 * @return The HTML file to show, or {@code null} when the player entered.
	 */
	public String enterGarden(Player player)
	{
		final Item weapon = player.getActiveWeaponInstance();
		final int weaponId = weapon == null ? 0 : weapon.getId();
		if ((player.getLevel() < MIN_LEVEL) || ((weaponId != FAIRY_BRUSH) && (weaponId != WITCH_BRUSH)))
		{
			return "34814-deny.htm";
		}
		
		final int playerId = player.getObjectId();
		final GardenSession openSession = _sessions.get(playerId);
		if ((openSession != null) && !openSession.claimed.get())
		{
			teleportExact(player, PLAYER_SPAWN, openSession.instance);
			return null;
		}
		
		final InstanceManager instanceManager = InstanceManager.getInstance();
		if (instanceManager.getInstanceTime(player, GARDEN_TEMPLATE_ID) > 0)
		{
			return "34814-deny.htm";
		}
		
		final Instance instance = instanceManager.createInstance(GARDEN_TEMPLATE_ID, player);
		if (instance == null)
		{
			return null;
		}
		
		// Only allowed players get the reenter time.
		instance.addAllowed(player);
		instance.setReenterTime();
		
		final GardenSession session = new GardenSession(playerId, instance, new Location(player.getX(), player.getY(), player.getZ(), player.getHeading()));
		session.introTask = ThreadPool.schedule(() -> showIntro(session, 0), INTRO_DELAY);
		session.watchTask = ThreadPool.scheduleAtFixedRate(() -> watchGarden(session), WATCH_INTERVAL, WATCH_INTERVAL);
		_sessions.put(playerId, session);
		teleportExact(player, PLAYER_SPAWN, instance);
		
		// A new visit starts without the buff of the last one.
		showLeaves(player, 1);
		applyGardenBuff(player, 0);
		return null;
	}
	
	/**
	 * Closes every garden when the event ends.<br>
	 * Online players are paid for their points first.
	 */
	public void stopEvent()
	{
		for (GardenSession session : _sessions.values())
		{
			final Player player = World.getPlayer(session.playerId);
			if (player == null)
			{
				destroySession(session);
			}
			else
			{
				claimPoints(player, session);
				leaveGarden(player, session);
			}
		}
	}
	
	@Override
	public String onFirstTalk(Npc npc, Player player)
	{
		final GardenSession session = _sessions.get(player.getObjectId());
		if (session == null)
		{
			return null;
		}
		
		final int points = session.points;
		final NpcHtmlMessage html = new NpcHtmlMessage(npc.getObjectId());
		html.setHtml(getHtm(player, "34815-01.htm"));
		html.replace("%points%", points);
		html.replace("%quality%", getBuffLevel(points));
		player.sendPacket(html);
		return null;
	}
	
	@Override
	public String onEvent(String event, Npc npc, Player player)
	{
		final GardenSession session = _sessions.get(player.getObjectId());
		if ((session == null) || !isInside(player, session))
		{
			return null;
		}
		
		if (event.equals("leaveGarden"))
		{
			leaveGarden(player, session);
		}
		else if (event.equals("claimRewards") && (session.exitTime != 0) && !session.claimed.get())
		{
			if (claimPoints(player, session) > 0)
			{
				session.exitTime = System.currentTimeMillis() + REWARDED_TIME;
				return "34815-02.htm";
			}
			
			leaveGarden(player, session);
		}
		
		return null;
	}
	
	@Override
	public void onTimerEvent(String event, Npc npc, Player player)
	{
		final int nymphId = npc.getObjectId();
		final NymphState state = _nymphs.get(nymphId);
		if (state == null)
		{
			return;
		}
		
		synchronized (state)
		{
			// Painted away while this timer waited.
			if (!_nymphs.containsKey(nymphId))
			{
				return;
			}
			
			switch (event)
			{
				case "NYMPH_TITLE":
				{
					npc.broadcastInfo();
					break;
				}
				case "NYMPH_CLOCK":
				{
					npc.broadcastPacket(new MagicSkillUse(npc, npc, RETURN_CLOCK, 1, CLOCK_TIME, 0));
					break;
				}
				case "RED_ADENA":
				{
					if (getRandom(100) < RED_ADENA_CHANCE)
					{
						giveReward(state.session, ADENA, ADENA_COUNT);
					}
					break;
				}
				case "NYMPH_EXPIRE":
				{
					// A paint that came first has moved the expire time, the margin covers timers that run early.
					if ((System.currentTimeMillis() + HIT_INTERVAL) < state.expireTime)
					{
						break;
					}
					
					if (state.color == YELLOW)
					{
						setColor(state, GREEN);
						startClock(npc);
						startExpire(state, NYMPH_TIME);
						break;
					}
					
					if (state.color == RED)
					{
						giveCrate(state.session, RED);
					}
					
					removeNymph(state);
					break;
				}
				default:
				{
					break;
				}
			}
		}
	}
	
	/**
	 * Paints the Nymph instead of damaging it.
	 * @param event The damage event of the Nymph.
	 * @return The {@code DamageReturn} that sets the damage to {@code 0}.
	 */
	public DamageReturn onNymphDamaged(OnCreatureDamageReceived event)
	{
		final Creature attacker = event.getAttacker();
		final Skill skill = event.getSkill();
		if ((attacker != null) && attacker.isPlayer() && (skill != null))
		{
			paintNymph(attacker.asPlayer(), event.getTarget().getObjectId(), skill.getId());
		}
		
		return new DamageReturn(false, true, false, 0);
	}
	
	private void paintNymph(Player player, int nymphId, int skillId)
	{
		final NymphState state = _nymphs.get(nymphId);
		if ((state == null) || ((skillId != YELLOW_SPLASH) && (skillId != RED_SPLASH) && (skillId != TAPESTRY)))
		{
			return;
		}
		
		synchronized (state)
		{
			// One cast paints once and a Nymph removed while this hit waited is gone.
			final long now = System.currentTimeMillis();
			if (state.locked || ((state.hitSkillId == skillId) && ((now - state.hitTime) < HIT_INTERVAL)) || !_nymphs.containsKey(nymphId))
			{
				return;
			}
			
			state.hitTime = now;
			state.hitSkillId = skillId;
			
			final int color = state.color;
			final Npc nymph = state.npc;
			final GardenSession session = state.session;
			if (color == GOLDEN)
			{
				addPoints(player, session, GOLDEN_POINTS);
				giveItems(player, ADENA, ADENA_COUNT);
				player.broadcastPacket(new MagicSkillUse(nymph, player, BONUS_TIME, 1, 0, 0));
				if (getRandom(10000) < JACKPOT_CHANCE)
				{
					giveItems(player, ADENA, JACKPOT_COUNT);
					final ExShowScreenMessage message = new ExShowScreenMessage(NpcStringId.CONGRATULATIONS_S1_RECEIVES_10_BILLION_ADENA_FOR_THE_COLORFUL_NYMPHS_EVENT, ExShowScreenMessage.TOP_CENTER, 10000, true, player.getName());
					for (Player online : World.getPlayers())
					{
						online.sendPacket(message);
					}
				}
				return;
			}
			
			if (color == RED)
			{
				if (skillId != TAPESTRY)
				{
					giveCrate(session, RED);
					removeNymph(state);
				}
				return;
			}
			
			final boolean green = color == GREEN;
			if (skillId == (green ? RED_SPLASH : YELLOW_SPLASH))
			{
				// The wrong color costs points and the Nymph ignores paint until it leaves.
				state.locked = true;
				clearStar(state);
				addPoints(player, session, green ? WRONG_GREEN_POINTS : WRONG_YELLOW_POINTS);
				if (!green)
				{
					setColor(state, GREEN);
				}
				
				cancelScriptTimer("NYMPH_CLOCK", nymph, null);
				startExpire(state, WRONG_PAINT_TIME);
				nymph.broadcastPacket(new MagicSkillUse(nymph, player, skillId, 1, 0, 0));
				return;
			}
			
			if (getRandom(100) >= PAINT_CHANCE)
			{
				return;
			}
			
			// A Nymph that turned green again pays nothing for the same yellow.
			final int points = green ? GREEN_POINTS : YELLOW_POINTS;
			if (!green || !state.yellowRewarded)
			{
				addPoints(player, session, now < state.starEnd ? points * 2 : points);
				giveCrate(session, color);
				state.yellowRewarded = true;
			}
			
			clearStar(state);
			cancelScriptTimer("NYMPH_CLOCK", nymph, null);
			if (getRandom(100) < GOLDEN_CHANCE)
			{
				setColor(state, GOLDEN);
				startExpire(state, GOLDEN_NYMPH_TIME);
				SkillData.getInstance().getSkill(GOLDEN_APPEARANCE, 1).applyEffects(nymph, player);
				player.broadcastPacket(new MagicSkillUse(nymph, player, GOLDEN_APPEARANCE, 1, 0, 0));
			}
			else if (green)
			{
				setColor(state, YELLOW);
				startExpire(state, NYMPH_TIME);
				startClock(nymph);
				rollStar(state);
			}
			else
			{
				setColor(state, RED);
				startExpire(state, RED_NYMPH_TIME);
				startScriptTimer("RED_ADENA", RED_ADENA_DELAY, nymph, null);
				nymph.broadcastSay(ChatType.NPC_GENERAL, RED_SAYINGS[getRandom(RED_SAYINGS.length)]);
				rollStar(state);
			}
			
			nymph.broadcastPacket(new MagicSkillUse(nymph, player, skillId, 1, 0, 0));
		}
	}
	
	/**
	 * Shows the intro messages one after the other and starts the painting after the last one.
	 * @param session The garden session.
	 * @param step The index of the message to show.
	 */
	private void showIntro(GardenSession session, int step)
	{
		final Player player = World.getPlayer(session.playerId);
		if (!isInside(player, session))
		{
			return;
		}
		
		if (step < INTRO_MESSAGES.length)
		{
			final int time = INTRO_TIMES[step];
			showOnScreenMsg(player, INTRO_MESSAGES[step], ExShowScreenMessage.TOP_CENTER, time, true);
			session.introTask = ThreadPool.schedule(() -> showIntro(session, step + 1), time);
			return;
		}
		
		for (int i = 0; i < NYMPH_COUNT; i++)
		{
			spawnNymph(session);
		}
		
		sendTimeLeft(player, PAINT_TIME);
		sendTwoLines(player, "Time for some fun!", "You have 3 minutes.");
		
		// Set last, the watch task replaces missing Nymphs from here on.
		session.paintEnd = System.currentTimeMillis() + PAINT_TIME;
	}
	
	/**
	 * Runs every second for one garden.<br>
	 * It handles players who leave or return, replaces missing Nymphs and ends the visit.
	 * @param session The garden session.
	 */
	private void watchGarden(GardenSession session)
	{
		final long now = System.currentTimeMillis();
		final Player player = World.getPlayer(session.playerId);
		if (!isInside(player, session))
		{
			if (session.absentSince == 0)
			{
				session.absentSince = now;
				if (player != null)
				{
					clearScreen(player);
				}
			}
			else if ((now - session.absentSince) > ABSENCE_TIME)
			{
				destroySession(session);
			}
			return;
		}
		
		if (session.absentSince != 0)
		{
			session.absentSince = 0;
			resumeGarden(player, session);
		}
		
		if (session.paintEnd == 0)
		{
			if ((session.exitTime != 0) && (now >= session.exitTime))
			{
				leaveGarden(player, session);
			}
			return;
		}
		
		if (now >= session.paintEnd)
		{
			session.paintEnd = 0;
			session.exitTime = now + REWARD_TIME;
			removeNymphs(session);
			clearScreen(player);
			addSpawn(ANNIE, GARDEN_CENTER.getX(), GARDEN_CENTER.getY(), GARDEN_CENTER.getZ(), 0, false, 0, false, session.instance.getId());
			sendTwoLines(player, player.getName() + " earns " + session.points + " point(s)!", "Talk to Annie to get your reward!");
			return;
		}
		
		final Queue<Long> respawns = session.respawns;
		for (int i = session.nymphs.size() + respawns.size(); i < NYMPH_COUNT; i++)
		{
			respawns.add(now + NYMPH_RESPAWN);
		}
		
		while (!respawns.isEmpty() && (respawns.peek() <= now))
		{
			respawns.poll();
			spawnNymph(session);
		}
	}
	
	private void resumeGarden(Player player, GardenSession session)
	{
		if (session.paintEnd != 0)
		{
			sendTimeLeft(player, Math.max(0, session.paintEnd - System.currentTimeMillis()));
		}
		else if (session.exitTime == 0)
		{
			// Left during the intro, it starts over.
			session.introTask.cancel(false);
			session.introTask = ThreadPool.schedule(() -> showIntro(session, 0), INTRO_DELAY);
		}
		
		// The buff saved at logout can belong to older points.
		if (!session.claimed.get())
		{
			final int buffLevel = session.buffLevel;
			applyGardenBuff(player, buffLevel);
			if (session.exitTime == 0)
			{
				showLeaves(player, getTier(buffLevel));
			}
		}
	}
	
	private void leaveGarden(Player player, GardenSession session)
	{
		clearScreen(player);
		
		// A player who already left stays where they are.
		if (isInside(player, session))
		{
			teleportExact(player, session.exitLocation, null);
		}
		
		destroySession(session);
	}
	
	private void destroySession(GardenSession session)
	{
		session.introTask.cancel(false);
		session.watchTask.cancel(false);
		if (_sessions.remove(session.playerId, session))
		{
			removeNymphs(session);
			session.instance.destroy();
		}
	}
	
	/**
	 * Pays the points as EXP, SP and buff, once per garden.
	 * @param player The {@code Player} who owns the garden.
	 * @param session The garden session.
	 * @return The paid buff level, or {@code 0} when there was nothing to pay.
	 */
	private int claimPoints(Player player, GardenSession session)
	{
		if (!session.claimed.compareAndSet(false, true))
		{
			return 0;
		}
		
		final int points;
		synchronized (session)
		{
			points = session.points;
			session.points = 0;
		}
		
		final int buffLevel = getBuffLevel(points);
		if (buffLevel > 0)
		{
			player.addExpAndSp(LEVEL_EXP[buffLevel - 1], LEVEL_SP[buffLevel - 1]);
			applyGardenBuff(player, buffLevel);
		}
		
		return buffLevel;
	}
	
	private void addPoints(Player player, GardenSession session, int points)
	{
		synchronized (session)
		{
			final int oldLevel = session.buffLevel;
			session.points = Math.max(0, session.points + points);
			final int newLevel = getBuffLevel(session.points);
			if (newLevel == oldLevel)
			{
				return;
			}
			
			session.buffLevel = newLevel;
			applyGardenBuff(player, newLevel);
			
			final int tier = getTier(newLevel);
			if (tier != getTier(oldLevel))
			{
				showLeaves(player, tier);
			}
			
			if (newLevel > oldLevel)
			{
				player.broadcastPacket(new MagicSkillUse(player, player, LEVEL_UP, tier, 0, 0));
			}
		}
	}
	
	private int getBuffLevel(int points)
	{
		int level = 0;
		while ((level < LEVEL_POINTS.length) && (points >= LEVEL_POINTS[level]))
		{
			level++;
		}
		
		return level;
	}
	
	/**
	 * Retrieves the color tier of a buff level.
	 * @param buffLevel The buff level.
	 * @return {@code 1} for green, {@code 2} for yellow and {@code 3} for red.
	 */
	private int getTier(int buffLevel)
	{
		if (buffLevel <= GREEN_TIER_MAX_LEVEL)
		{
			return 1;
		}
		
		return buffLevel <= YELLOW_TIER_MAX_LEVEL ? 2 : 3;
	}
	
	private void applyGardenBuff(Player player, int level)
	{
		if (level == 0)
		{
			player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, GARDEN_BUFF);
			return;
		}
		
		SkillData.getInstance().getSkill(GARDEN_BUFF, level).applyEffects(player, player);
		player.broadcastPacket(new MagicSkillUse(player, player, GARDEN_BUFF, level, 0, 0));
	}
	
	/**
	 * Shows the falling leaves of a tier on the screen of the player.<br>
	 * The green tier has none.
	 * @param player The {@code Player} who sees the leaves.
	 * @param tier The color tier.
	 */
	private void showLeaves(Player player, int tier)
	{
		if (tier == 1)
		{
			player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, SCREEN_LEAVES);
			return;
		}
		
		SkillData.getInstance().getSkill(SCREEN_LEAVES, tier).applyEffects(player, player);
		player.broadcastPacket(new MagicSkillUse(player, player, SCREEN_LEAVES, tier, 0, 0));
	}
	
	private void clearScreen(Player player)
	{
		showLeaves(player, 1);
		player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, GOLDEN_APPEARANCE);
		player.sendPacket(new ExSendUIEvent(player));
	}
	
	private void spawnNymph(GardenSession session)
	{
		// Five tries for a place with some distance to the others.
		final int z = GARDEN_CENTER.getZ();
		int x = 0;
		int y = 0;
		boolean crowded = true;
		for (int attempt = 0; crowded && (attempt < 5); attempt++)
		{
			final double angle = Math.toRadians(getRandom(360));
			final int distance = getRandom(SPAWN_RADIUS);
			x = GARDEN_CENTER.getX() + (int) (Math.cos(angle) * distance);
			y = GARDEN_CENTER.getY() + (int) (Math.sin(angle) * distance);
			crowded = false;
			for (NymphState other : session.nymphs.values())
			{
				if (other.npc.isInsideRadius2D(x, y, z, SPAWN_DISTANCE))
				{
					crowded = true;
					break;
				}
			}
		}
		
		final Npc nymph = addSpawn(NYMPH, x, y, z, getRandom(65535), false, 0, false, session.instance.getId());
		final int nymphId = nymph.getObjectId();
		final NymphState state = new NymphState(nymph, session);
		synchronized (state)
		{
			_nymphs.put(nymphId, state);
			session.nymphs.put(nymphId, state);
			setColor(state, getRandom(100) < YELLOW_SPAWN_CHANCE ? YELLOW : GREEN);
			startExpire(state, NYMPH_TIME);
			startClock(nymph);
			rollStar(state);
		}
	}
	
	private void removeNymphs(GardenSession session)
	{
		for (NymphState state : session.nymphs.values())
		{
			removeNymph(state);
		}
	}
	
	private void removeNymph(NymphState state)
	{
		final Npc nymph = state.npc;
		final int nymphId = nymph.getObjectId();
		_nymphs.remove(nymphId);
		state.session.nymphs.remove(nymphId);
		
		// This also cancels the timers of the Nymph.
		nymph.deleteMe();
	}
	
	private void setColor(NymphState state, int color)
	{
		final Npc nymph = state.npc;
		state.color = color;
		nymph.setDisplayEffect(color);
		nymph.setTitle(COLOR_TITLES[color - 1]);
		nymph.broadcastInfo();
		startScriptTimer("NYMPH_TITLE", 500, nymph, null);
	}
	
	private void startExpire(NymphState state, int time)
	{
		final Npc nymph = state.npc;
		state.expireTime = System.currentTimeMillis() + time;
		cancelScriptTimer("NYMPH_EXPIRE", nymph, null);
		startScriptTimer("NYMPH_EXPIRE", time, nymph, null);
	}
	
	private void startClock(Npc nymph)
	{
		cancelScriptTimer("NYMPH_CLOCK", nymph, null);
		startScriptTimer("NYMPH_CLOCK", CLOCK_DELAY, nymph, null);
	}
	
	private void rollStar(NymphState state)
	{
		if (getRandom(100) >= STAR_CHANCE)
		{
			return;
		}
		
		final Npc nymph = state.npc;
		state.starEnd = System.currentTimeMillis() + STAR_TIME;
		SkillData.getInstance().getSkill(LUCKY_STAR, 1).applyEffects(nymph, nymph);
		nymph.broadcastPacket(new MagicSkillUse(nymph, nymph, LUCKY_STAR, 1, STAR_TIME, 0));
	}
	
	private void clearStar(NymphState state)
	{
		state.starEnd = 0;
		state.npc.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, LUCKY_STAR);
	}
	
	private void giveCrate(GardenSession session, int color)
	{
		final int index = color - 1;
		if (getRandom(100) < CRATE_CHANCES[index])
		{
			giveReward(session, getRandom(100) < PACK_CHANCE ? PACKS[index] : CRATES[index], 1);
		}
	}
	
	private void giveReward(GardenSession session, int itemId, int count)
	{
		final Player player = World.getPlayer(session.playerId);
		if (player != null)
		{
			giveItems(player, itemId, count);
		}
	}
	
	private boolean isInside(Player player, GardenSession session)
	{
		return (player != null) && player.isOnline() && (player.getInstanceId() == session.instance.getId());
	}
	
	private void teleportExact(Player player, Location location, Instance instance)
	{
		if (player.isMounted())
		{
			player.dismount();
		}
		
		// Only flying players keep the given Z, the garden has no geodata to land on.
		player.setFlying(true);
		try
		{
			player.teleToLocation(location, instance);
		}
		finally
		{
			player.setFlying(false);
		}
	}
	
	private void sendTimeLeft(Player player, long time)
	{
		player.sendPacket(new ExSendUIEvent(player, false, false, (int) (time / 1000), 0, "Time left"));
	}
	
	/**
	 * Shows two lines in the middle of the screen.<br>
	 * The client aligns them to the left, so the shorter line is moved with spaces.
	 * @param player The {@code Player} who sees the message.
	 * @param firstLine The first line.
	 * @param secondLine The second line.
	 */
	private void sendTwoLines(Player player, String firstLine, String secondLine)
	{
		final int difference = secondLine.length() - firstLine.length();
		final String padding = " ".repeat(Math.abs(difference));
		player.sendPacket(new ExShowScreenMessage(difference > 0 ? padding + firstLine + "\n" + secondLine : firstLine + "\n" + padding + secondLine, ExShowScreenMessage.TOP_CENTER, MESSAGE_TIME, 0, false, true));
	}
	
	public static void main(String[] args)
	{
		new ColorfulNymphs();
	}
}
