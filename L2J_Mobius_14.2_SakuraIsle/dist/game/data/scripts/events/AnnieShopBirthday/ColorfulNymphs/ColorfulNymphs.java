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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import org.l2jmobius.commons.threads.ThreadPool;
import org.l2jmobius.gameserver.entity.Location;
import org.l2jmobius.gameserver.entity.World;
import org.l2jmobius.gameserver.entity.actor.Npc;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.instancezone.Instance;
import org.l2jmobius.gameserver.entity.item.instance.Item;
import org.l2jmobius.gameserver.managers.InstanceManager;
import org.l2jmobius.gameserver.mechanics.events.EventType;
import org.l2jmobius.gameserver.mechanics.events.ListenerRegisterType;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterEvent;
import org.l2jmobius.gameserver.mechanics.events.annotations.RegisterType;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.creature.OnCreatureDamageReceived;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.player.OnPlayerLogin;
import org.l2jmobius.gameserver.mechanics.events.holders.actor.player.OnPlayerLogout;
import org.l2jmobius.gameserver.mechanics.events.returns.DamageReturn;
import org.l2jmobius.gameserver.mechanics.script.Script;
import org.l2jmobius.gameserver.mechanics.skill.AbnormalVisualEffect;
import org.l2jmobius.gameserver.mechanics.skill.Skill;
import org.l2jmobius.gameserver.mechanics.skill.enums.SkillFinishType;
import org.l2jmobius.gameserver.mechanics.skill.holders.SkillHolder;
import org.l2jmobius.gameserver.network.NpcStringId;
import org.l2jmobius.gameserver.network.enums.ChatType;
import org.l2jmobius.gameserver.network.serverpackets.ExSendUIEvent;
import org.l2jmobius.gameserver.network.serverpackets.ExShowScreenMessage;
import org.l2jmobius.gameserver.network.serverpackets.MagicSkillUse;
import org.l2jmobius.gameserver.network.serverpackets.NpcHtmlMessage;

/**
 * Colorful Nymphs event - year 2025
 * https://web.archive.org/web/20261214202707/https://l2wiki.com/main/events_and_promos/3335.html
 * @author Notorion
 */
public class ColorfulNymphs extends Script
{
	// NPCs
	private static final int INSTANCE_TEMPLATE_ID = 354; // Nymph Garden
	private static final int ANNIE_END = 34815; // Annie - Instance
	private static final int NYMPH = 19910; // Nymph - Original
	
	// Paint and event skills
	private static final int SKILL_YELLOW = 39921; // Yellow Color Splash
	private static final int SKILL_RED = 39922; // Red Color Splash
	private static final int SKILL_AUTUMN = 39923; // Autumn Tapestry (AoE, 11s reuse)
	private static final int SKILL_GOLDEN_APPEARANCE = 62375; // Golden Nymph's Appearance
	private static final int SKILL_BUFF = 62376; // Colorful Nymphs Lv. 1-20
	private static final int SKILL_TIME_TO_RETURN = 62371; // Skill - Time to Return
	
	private static final int SKILL_LEVELUP = 62365; // Presentation Skill - Level-Up (tier level-up presentation - Lv.1, Lv.2, Lv.3).
	
	private static final int SKILL_WORLD = 62374; // World in Green/Yellow/Red (screen leaf effect).
	private static final int SKILL_LUCKY_STAR = 62372; // Lucky Star (star effect on Nymph).
	private static final int SKILL_BONUS_TIME = 62370; // Bonus time - Presentation (played on player on Golden Nymph reward).
	
	// Tier skill holders
	private static SkillHolder[] createHolders(int skillId, int maxLevel)
	{
		final SkillHolder[] holders = new SkillHolder[maxLevel + 1];
		for (int level = 1; level <= maxLevel; level++)
		{
			holders[level] = new SkillHolder(skillId, level);
		}
		return holders;
	}
	
	private static final SkillHolder[] HOLDERS_BUFF = createHolders(SKILL_BUFF, 20);
	private static final SkillHolder[] HOLDERS_LEVELUP = createHolders(SKILL_LEVELUP, 3);
	private static final SkillHolder[] HOLDERS_WORLD = createHolders(SKILL_WORLD, 3);
	private static final SkillHolder HOLDER_GOLDEN_APPEARANCE = new SkillHolder(SKILL_GOLDEN_APPEARANCE, 1);
	private static final SkillHolder HOLDER_TIME_TO_RETURN = new SkillHolder(SKILL_TIME_TO_RETURN, 1);
	private static final SkillHolder HOLDER_LUCKY_STAR = new SkillHolder(SKILL_LUCKY_STAR, 1);
	
	// Items
	private static final int BRUSH_FAIRY = 83643; // Fairy's Brush
	private static final int BRUSH_WITCH = 83644; // Witch's Brush
	private static final int ADENA = 57; // Adena
	private static final int GREEN_CRATE = 83647; // Green Nymph's Crate (Event)
	private static final int YELLOW_CRATE = 83648; // Yellow Nymph's Crate (Event)
	private static final int RED_CRATE = 83649; // Red Nymph's Crate (Event)
	private static final int GREEN_PACK = 83650; // Green Nymph's Pack (Event)
	private static final int YELLOW_PACK = 83651; // Yellow Nymph's Pack (Event)
	private static final int RED_PACK = 83652; // Red Nymph's Pack (Event)
	
	// Circle of radius 300 around (-77996, 183623, -13186)
	private static final Location GARDEN_CENTER = new Location(-77996, 183623, -13186);
	private static final Location PLAYER_SPAWN = new Location(-78063, 182452, -13186, 16384);
	private static final Location ANNIE_CITY_EXIT_LOC = new Location(80933, 147944, -3448);
	private static final int SPAWN_RADIUS = 300;
	
	// Session
	private static final int SESSION_TIME = 180000; // Garden coloring session duration (3 minutes).
	private static final int INSTANCE_EXIT_TIME = 59000; // 59 seconds after the 3 minutes to claim the reward.
	// Intro messages upon entering
	private static final int INTRO_WELCOME_DELAY = 7000; // 7s after entering
	private static final int INTRO_WELCOME_TIME = 4000; // "Welcome..." for 4s.
	private static final int INTRO_BRUSH_TIME = 6000; // "Equip the Brush..." for 6s.
	private static final int INTRO_RULES_TIME = 6000; // Color rules for 6s.
	
	private static final NpcStringId STR_WELCOME = NpcStringId.WELCOME_TO_THE_NYMPH_GARDEN; // 3000487
	private static final NpcStringId STR_BRUSH = NpcStringId.EQUIP_THE_BRUSH_AND_PAINT_NYMPHS_IN_RIGHT_COLORS; // 3000488
	private static final NpcStringId STR_RULES = NpcStringId.THE_GREEN_NYMPH_SHOULD_BE_PAINTED_YELLOW_AND_THE_YELLOW_NYMPH_RED_IF_YOU_ARE_LUCKY_YOU_WILL_MEET_THE_GOLDEN_NYMPH; // 3000489
	
	// Anti-stuck (onPopulationCheck): maximum lifetime + margin before removing
	// a stuck Nymph if the normal NYMPH_EXPIRE timer fails (Red 4s+2s, Golden 7s+5s, Normal 10s+5s).
	private static final int STUCK_RED_MAX = 6000;
	private static final int STUCK_GOLDEN_MAX = 12000;
	private static final int STUCK_NORMAL_MAX = 15000;
	
	// Wrong skill on Nymph: locks painting and despawns after 5s.
	private static final int WRONG_PAINT_TIME = 5000;
	
	private static final int RED_ADENA_DELAY = 2000; // 2s after transforming into Red Nymph
	private static final int RED_ADENA_CHANCE = 30; // Chance (%) for Red Nymph Adena reward
	
	// 3 random Red Nymph lines - NpcStringId (3000484-3000486)
	private static final NpcStringId[] RED_SAYINGS =
	{
		NpcStringId.WHEN_THE_SUN_SETS_MY_TIME_WILL_BE_OVER,
		NpcStringId.WHEN_THE_LAST_LEAF_FALLS_IN_THE_LIGHT_OF_THE_SETTING_SUN_YOU_WILL_HAVE_LUCK_AGAIN,
		NpcStringId.WHEN_THE_LAST_LEAVES_BECOME_RED_A_MIRACLE_WILL_OCCUR
	};
	
	// Number of Nymphs maintained in the garden
	private static final int POPULATION_TARGET = 7; // Maximum Nymphs present in the garden
	
	private static final int POPULATION_CHECK_DELAY = 1000; // 1s check interval to refill population and process 5s respawns
	private static final int MIN_SPAWN_DISTANCE = 100; // Minimum distance between two spawned Nymphs
	
	private static final int NYMPH_TIME_NORMAL = 10000; // 10s per Nymph
	
	private static final int NYMPH_TIME_GOLDEN = 7000; // 7s for Golden Nymph
	private static final int NYMPH_TIME_PAINTED = 10000; // 10s for painted Nymph (timer resets on paint)
	
	private static final int CLOCK_DELAY = 3000; // 3s after color change, clock (62371) appears for 7s until 10s expire
	
	private static final int STAR_TIME = 5000; // Lucky Star stays on the Nymph for 5s before removal.
	
	// Lucky Star spawns by chance, not fixed delay or count
	private static final int STAR_CHANCE = 4; // 4% per spawn
	private static final int NYMPH_TIME_RED = 4000; // ~4s for Red Nymph
	
	private static final int GOLDEN_TRANSFORM_CHANCE = 5; // % chance for a Nymph to transform into Golden
	
	private static final int PAINT_CHANGE_CHANCE = 95; // % chance for a CORRECT paint to change the Nymph color. The site (L2Wiki 3335) gives no number
	
	private static final int YELLOW_SPAWN_CHANCE = 15; // % chance for a Nymph to spawn Yellow
	
	private static final int MIN_LEVEL = 105; // Lv. 105+ required to participate
	
	private static final int STATE_GREEN = 1; // 1 = Green with effect (v_22an_greentree_change)
	private static final int STATE_YELLOW = 2; // 2 = Yellow
	private static final int STATE_RED = 3; // 3 = Red
	private static final int STATE_GOLDEN = 4; // 4 = Golden
	
	// Screen leaf effects
	private static final AbnormalVisualEffect SCREEN_GREEN = AbnormalVisualEffect.V_22AN_GREENTREE_AVE; // Green leaf effect (unused in second version)
	private static final AbnormalVisualEffect SCREEN_YELLOW = AbnormalVisualEffect.V_22AN_YELLOWTREE_AVE; // Yellow leaves during Yellow tier
	private static final AbnormalVisualEffect SCREEN_RED = AbnormalVisualEffect.V_22AN_REDTREE_AVE; // Red leaves during Red tier
	private static final AbnormalVisualEffect SCREEN_GOLD = AbnormalVisualEffect.V_22AN_GOLDTREE_AVE; // Gold leaves while a Golden Nymph is present
	
	// Lucky Star visual effect
	private static final AbnormalVisualEffect STAR_EFFECT = AbnormalVisualEffect.S_EV_LUCKYTREE_AVE_BODY; // S_EV_LUCKYTREE_AVE_BODY (1236).
	
	private static final int PTS_GREEN_YELLOW = 5; // Green Nymph + Yellow skill: +5
	private static final int PTS_GREEN_RED = -5; // Green Nymph + Red skill: -5
	private static final int PTS_GREEN_AUTUMN = 5; // Green Nymph + Autumn skill: +5
	private static final int PTS_YELLOW_YELLOW = -20; // Yellow Nymph + Yellow skill: -20
	private static final int PTS_YELLOW_RED = 20; // Yellow Nymph + Red skill: +20
	private static final int PTS_YELLOW_AUTUMN = 20; // Yellow Nymph + Autumn skill: +20
	private static final int PTS_GOLDEN_ANY = 20; // Golden Nymph + any skill: +20
	private static final int GOLDEN_ADENA = 222222; // Adena per paint on the Golden Nymph - besides the 222,222 per hit, low chance of 10 billion Adena)
	private static final long GOLDEN_JACKPOT_ADENA = 10000000000L; // 10 billion Adena jackpot from Golden Nymph
	private static final int GOLDEN_JACKPOT_CHANCE = 4; // out of 10000 = 0.04%
	
	private static final int CRATE_CHANCE_GREEN = 10;
	private static final int CRATE_CHANCE_YELLOW = 7;
	private static final int CRATE_CHANCE_RED = 4;
	private static final int PACK_SHARE = 15;
	
	// Point thresholds -> buff 62376 levels (1-20; last tier is 2701+).
	private static final int[] POINTS_MIN =
	{
		1, 51, 101, 151, 201, 301, 401, 501, 601, 701, 851, 1001, 1151, 1301, 1501, 1701, 1901, 2101, 2301, 2701
	};
	// Direct tier EXP and SP (L2Wiki 3335). Index = buff level - 1.
	private static final long[] TIER_EXP =
	{
		161693484L, 202116855L, 252646069L, 315807587L, 394759483L, 986898708L, 1644831181L, 2741385301L, 4568975502L, 6527107860L,
		9324439800L, 18648879600L, 37297759200L, 74595518400L, 76087428768L, 79891800206L, 83886390217L, 88080709728L, 96888780700L, 106577658770L
	};
	private static final int[] TIER_SP =
	{
		8610, 10762, 13453, 16816, 21020, 52550, 87583, 145971, 243285, 347550,
		496500, 993000, 1986000, 3972000, 4051440, 4254012, 4466713, 4690048, 5159053, 5674958
	};
	
	// Intro message duration
	private static final int START_MESSAGE_TIME = 5000;
	
	// Buff tier ranges: Green 1-5, Yellow 6-12, Red 13-20
	private static final int TIER_GREEN_MAX = 5;
	private static final int TIER_YELLOW_MAX = 12;
	
	private static final Set<String> INTERNAL_EVENTS = Set.of("GARDEN_WATCH", "POPULATION_CHECK", "RED_ADENA", "NYMPH_EXPIRE", "NYMPH_TITLE", "NYMPH_CLOCK", "STAR_EXPIRE", "INTRO_WELCOME", "INTRO_BRUSH", "INTRO_RULES", "SESSION_START", "SESSION_END", "INSTANCE_EXIT");
	
	// Event state
	private static class GardenSession
	{
		volatile Instance instance; // Own garden instance
		volatile Location exitLoc; // Return location in the entry town
		volatile int points; // Current session points
		volatile int buffLevel; // Current buff 62376 level (reapplied only on change)
		volatile long sessionEnd; // End of 3 min session (millis); 0 = not active.
		volatile long disconnectTime; // Player disconnect timestamp
		volatile long enterTime;
		volatile long exitTime; // Forced exit timestamp
		volatile boolean roundsActive; // Whether Nymph population is maintained
		volatile boolean sessionStarted; // True once intro finishes and session starts
		final AtomicBoolean ended = new AtomicBoolean(false); // Guards endSession against concurrent timer/watchdog
		
		volatile ScheduledFuture<?> introFuture;
		volatile ScheduledFuture<?> sessionEndFuture;
		volatile ScheduledFuture<?> exitFuture;
		final AtomicBoolean claimed = new AtomicBoolean(false); // Prevents duplicate reward claims.
		final ConcurrentLinkedQueue<Long> respawnQueue = new ConcurrentLinkedQueue<>(); // 5s respawn queue
		final Map<Integer, NymphState> nymphs = new ConcurrentHashMap<>(); // Active Nymphs in the Garden
	}
	
	private static class NymphState
	{
		final Npc npc;
		int ownerId;
		volatile int color; // STATE_GREEN / YELLOW / RED / GOLDEN
		long colorTime;
		boolean locked; // Wrong paint lock: ignores skills for 5s
		boolean star; // Has Lucky Star active
		int lastPainterId; // Last painter objectId (for crate/adena)
		boolean hasLastPaint;
		boolean yellowRewarded; // Prevents farming +5/crate by repeating Green -> Yellow on the same Nymph.
		long lastHit; // Per-Nymph+skill hit throttle
		int lastHitSkill; // Last accepted skill ID.
		
		NymphState(Npc npc, int color)
		{
			this.npc = npc;
			this.color = color;
			colorTime = System.currentTimeMillis();
		}
	}
	
	private final Map<Integer, GardenSession> _sessions = new ConcurrentHashMap<>();
	private final Map<Integer, NymphState> _nymphs = new ConcurrentHashMap<>();
	private final AtomicBoolean _gardenWatchRunning = new AtomicBoolean(false);
	private final AtomicBoolean _populationCheckRunning = new AtomicBoolean(false);
	private volatile ScheduledFuture<?> _gardenWatchFuture;
	private volatile ScheduledFuture<?> _populationCheckFuture;
	
	private ColorfulNymphs()
	{
		addStartNpc(ANNIE_END);
		addFirstTalkId(ANNIE_END);
		addTalkId(ANNIE_END);
		// Nymph is Folk (non-Attackable), so onAttack never fires; use OnCreatureDamageReceived.
		registerFunction(e -> onCreatureDamageReceived((OnCreatureDamageReceived) e), EventType.ON_CREATURE_DAMAGE_RECEIVED, ListenerRegisterType.NPC, NYMPH);
	}
	
	private GardenSession session(Player player)
	{
		return (player == null) ? null : _sessions.get(player.getObjectId());
	}
	
	private int pointsOf(Player player)
	{
		final GardenSession session = session(player);
		return (session == null) ? 0 : session.points;
	}
	
	private int colorOf(Npc nymph)
	{
		final NymphState state = (nymph == null) ? null : _nymphs.get(nymph.getObjectId());
		if (state == null)
		{
			return STATE_GREEN;
		}
		return state.color;
	}
	
	private static void cancelFuture(ScheduledFuture<?> future)
	{
		if (future != null)
		{
			future.cancel(false);
		}
	}
	
	public void stopEvent()
	{
		cancelFuture(_gardenWatchFuture);
		_gardenWatchFuture = null;
		_gardenWatchRunning.set(false);
		cancelFuture(_populationCheckFuture);
		_populationCheckFuture = null;
		_populationCheckRunning.set(false);
		for (int playerId : new ArrayList<>(_sessions.keySet()))
		{
			final Player player = World.getPlayer(playerId);
			if ((player != null) && player.isOnline())
			{
				leaveGarden(player);
			}
			else
			{
				destroySession(playerId);
			}
		}
		for (NymphState state : new ArrayList<>(_nymphs.values()))
		{
			removeNymph(state.npc);
		}
	}
	
	/**
	 * Marks player disconnect; session remains active for up to 60s.
	 */
	@RegisterEvent(EventType.ON_PLAYER_LOGOUT)
	@RegisterType(ListenerRegisterType.GLOBAL_PLAYERS)
	public void onPlayerLogout(OnPlayerLogout event)
	{
		final Player player = event.getPlayer();
		final GardenSession session = session(player);
		if ((session != null) && (session.disconnectTime == 0))
		{
			session.disconnectTime = System.currentTimeMillis();
		}
	}
	
	/**
	 * Resumes an active session when the player logs back in inside the instance.
	 */
	private void resumeInsideGarden(Player player, GardenSession session)
	{
		if (!session.sessionStarted && (session.exitTime == 0))
		{
			cancelFuture(session.introFuture);
			session.introFuture = ThreadPool.schedule(() -> onIntro(player, STR_WELCOME, INTRO_WELCOME_TIME, 1), INTRO_WELCOME_DELAY);
		}
		else
		{
			resendSessionTimer(player, session);
		}
		if (session.roundsActive)
		{
			updatePlayerScreenEffect(player);
		}
		// Refund while the player is offline:
		// returns the buff id 62376 back to matching the points.
		if (session.sessionStarted && !session.claimed.get())
		{
			final int buffLevel;
			synchronized (session)
			{
				buffLevel = session.buffLevel;
			}
			if (buffLevel > 0)
			{
				applyEventBuff(player, buffLevel);
			}
			else
			{
				player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, SKILL_BUFF);
			}
		}
	}
	
	@RegisterEvent(EventType.ON_PLAYER_LOGIN)
	@RegisterType(ListenerRegisterType.GLOBAL_PLAYERS)
	public void onPlayerLogin(OnPlayerLogin event)
	{
		final Player player = event.getPlayer();
		final GardenSession session = session(player);
		if ((session == null) || (session.disconnectTime == 0))
		{
			return;
		}
		if ((System.currentTimeMillis() - session.disconnectTime) > 60000)
		{
			destroySession(player.getObjectId()); // Destroys the instance after 60s if the player does not return
		}
		else if (isInGarden(player))
		{
			session.disconnectTime = 0;
			resumeInsideGarden(player, session);
		}
	}
	
	@Override
	public String onFirstTalk(Npc npc, Player player)
	{
		// End-of-session Annie displays the player's current points and quality
		// The values are dynamic
		final int points = pointsOf(player);
		final int quality = getBuffLevel(points); // Quality = buff level
		final NpcHtmlMessage html = new NpcHtmlMessage(npc.getObjectId());
		String content = getHtm(player, "34815-01.htm");
		if (content == null)
		{
			return null;
		}
		content = content.replace("%points%", String.valueOf(points));
		content = content.replace("%quality%", String.valueOf(quality));
		html.setHtml(content);
		player.sendPacket(html);
		return null;
	}
	
	@Override
	public void onTimerEvent(String event, Npc npc, Player player)
	{
		onEvent(event, npc, player);
	}
	
	@Override
	public String onEvent(String event, Npc npc, Player player)
	{
		if ((player != null) && INTERNAL_EVENTS.contains(event))
		{
			return null;
		}
		switch (event)
		{
			case "claimRewards":
			{
				return claimRewards(npc, player);
			}
			case "leaveGarden":
			{
				return ((player != null) && (session(player) != null) && isInGarden(player)) ? leaveGarden(player) : null;
			}
			case "RED_ADENA":
			{
				onRedAdena(npc);
				return null;
			}
			case "NYMPH_EXPIRE":
			{
				expireNymph(npc);
				return null;
			}
			case "NYMPH_TITLE":
			{
				if ((npc != null) && _nymphs.containsKey(npc.getObjectId()))
				{
					npc.broadcastInfo();
				}
				return null;
			}
			case "NYMPH_CLOCK":
			{
				onNymphClock(npc);
				return null;
			}
			case "STAR_EXPIRE":
			{
				// Star lasts 5s
				clearStarNymphIf(npc);
				return null;
			}
			default:
			{
				return null;
			}
		}
	}
	
	/**
	 * Periodic 2s watchdog checking active garden sessions and disconnects.
	 */
	private void onGardenWatch()
	{
		final long now = System.currentTimeMillis();
		for (int playerId : new ArrayList<>(_sessions.keySet()))
		{
			final GardenSession session = _sessions.get(playerId);
			if (session == null)
			{
				continue;
			}
			final Player watchPlayer = World.getPlayer(playerId);
			final boolean online = (watchPlayer != null) && watchPlayer.isOnline();
			if (!online)
			{
				if (session.disconnectTime == 0)
				{
					session.disconnectTime = now;
				}
				else if ((now - session.disconnectTime) > 60000)
				{
					destroySession(playerId); // Did not return within 1 min.
				}
				continue;
			}
			if (session.disconnectTime != 0)
			{
				if ((now - session.disconnectTime) > 60000)
				{
					destroySession(playerId); // Did not re-enter in time.
				}
				else if (isInGarden(watchPlayer))
				{
					// Server restored player inside the instance.
					session.disconnectTime = 0;
					resumeInsideGarden(watchPlayer, session);
				}
				// Outside garden within grace window
				continue;
			}
			if (isInGarden(watchPlayer))
			{
				if ((session.sessionEnd != 0) && (now >= session.sessionEnd))
				{
					endSession(watchPlayer);
				}
				if ((session.exitTime != 0) && (now >= session.exitTime))
				{
					leaveGarden(watchPlayer);
					continue;
				}
				if (session.roundsActive)
				{
					updatePlayerScreenEffect(watchPlayer); // Update screen leaf effect
				}
			}
			else if ((now - session.enterTime) > 10000)
			{
				leaveGarden(watchPlayer);
			}
		}
		if (!_sessions.isEmpty())
		{
			_gardenWatchFuture = ThreadPool.schedule(this::onGardenWatch, 2000);
		}
		else
		{
			_gardenWatchRunning.set(false);
			if (!_sessions.isEmpty() && _gardenWatchRunning.compareAndSet(false, true))
			{
				_gardenWatchFuture = ThreadPool.schedule(this::onGardenWatch, 2000);
			}
		}
	}
	
	private void resendSessionTimer(Player player, GardenSession session)
	{
		final long remaining = session.sessionEnd - System.currentTimeMillis();
		if (remaining > 0)
		{
			player.sendPacket(new ExSendUIEvent(player, false, false, (int) (remaining / 1000), 0, "Time left"));
		}
	}
	
	/**
	 * Maintains 7 Nymphs per garden (5s respawn) and removes stuck Nymphs.
	 */
	private void onPopulationCheck()
	{
		boolean anyActive = false;
		final long now = System.currentTimeMillis();
		for (Map.Entry<Integer, GardenSession> entry : new ArrayList<>(_sessions.entrySet()))
		{
			final GardenSession session = entry.getValue();
			if (!session.roundsActive)
			{
				continue;
			}
			anyActive = true;
			final Player gardenPlayer = World.getPlayer(entry.getKey());
			if ((gardenPlayer == null) || !gardenPlayer.isOnline() || !isInGarden(gardenPlayer))
			{
				continue; // Disconnect/escape is handled by GARDEN_WATCH
			}
			List<Npc> nymphs = getPlayerNymphs(gardenPlayer);
			for (Npc stuck : nymphs)
			{
				final NymphState state = _nymphs.get(stuck.getObjectId());
				if (state == null)
				{
					continue;
				}
				final boolean stuckNymph;
				synchronized (state)
				{
					final int stuckMax = (state.color == STATE_RED) ? STUCK_RED_MAX : (state.color == STATE_GOLDEN) ? STUCK_GOLDEN_MAX : STUCK_NORMAL_MAX;
					stuckNymph = ((now - state.colorTime) > stuckMax);
				}
				if (stuckNymph)
				{
					removeStuckNymph(stuck);
				}
			}
			nymphs = getPlayerNymphs(gardenPlayer);
			final int missing = POPULATION_TARGET - nymphs.size() - session.respawnQueue.size();
			for (int i = 0; i < missing; i++)
			{
				session.respawnQueue.add(now + 5000);
			}
			int alive = nymphs.size();
			Long due;
			while (((due = session.respawnQueue.peek()) != null) && (due <= now))
			{
				session.respawnQueue.poll();
				if (alive < POPULATION_TARGET)
				{
					spawnNymph(gardenPlayer);
					alive++;
				}
			}
		}
		if (anyActive)
		{
			_populationCheckFuture = ThreadPool.schedule(this::onPopulationCheck, POPULATION_CHECK_DELAY);
		}
		else
		{
			_populationCheckRunning.set(false);
			boolean recheckActive = false;
			for (GardenSession recheck : _sessions.values())
			{
				if (recheck.roundsActive)
				{
					recheckActive = true;
					break;
				}
			}
			if (recheckActive && _populationCheckRunning.compareAndSet(false, true))
			{
				_populationCheckFuture = ThreadPool.schedule(this::onPopulationCheck, POPULATION_CHECK_DELAY);
			}
		}
	}
	
	private void onRedAdena(Npc npc)
	{
		final NymphState state = (npc == null) ? null : _nymphs.get(npc.getObjectId());
		int painterId = 0;
		if (state != null)
		{
			synchronized (state)
			{
				if ((state.color == STATE_RED) && state.hasLastPaint && (getRandom(100) < RED_ADENA_CHANCE))
				{
					painterId = state.lastPainterId;
				}
			}
		}
		if (painterId != 0)
		{
			final Player painter = World.getPlayer(painterId);
			if (painter != null)
			{
				giveItems(painter, ADENA, GOLDEN_ADENA);
			}
		}
	}
	
	private void onNymphClock(Npc npc)
	{
		if ((npc != null) && _nymphs.containsKey(npc.getObjectId()))
		{
			final int color = colorOf(npc);
			if ((color == STATE_GREEN) || (color == STATE_YELLOW))
			{
				applyClock(npc);
			}
		}
	}
	
	private void onIntro(Player player, NpcStringId stringId, int time, int step)
	{
		final GardenSession session = session(player);
		if ((player != null) && player.isOnline() && (session != null) && isInGarden(player))
		{
			showOnScreenMsg(player, stringId, ExShowScreenMessage.TOP_CENTER, time, true);
			if (step == 1)
			{
				session.introFuture = ThreadPool.schedule(() -> onIntro(player, STR_BRUSH, INTRO_BRUSH_TIME, 2), time);
			}
			else if (step == 2)
			{
				session.introFuture = ThreadPool.schedule(() -> onIntro(player, STR_RULES, INTRO_RULES_TIME, 3), time);
			}
			else
			{
				session.introFuture = ThreadPool.schedule(() -> onSessionStart(player), time);
			}
		}
	}
	
	/** Starts the 3-minute garden session and spawns the initial Nymphs. */
	private void onSessionStart(Player player)
	{
		final GardenSession session = session(player);
		if ((player == null) || (session == null) || session.sessionStarted || !isInGarden(player))
		{
			return;
		}
		session.sessionStarted = true;
		showSessionTimer(player); // "Time left" 03:00
		session.sessionEnd = System.currentTimeMillis() + SESSION_TIME;
		session.sessionEndFuture = ThreadPool.schedule(() -> endSession(player), SESSION_TIME - 1000);
		sendCenteredTwoLineMessage(player, "Time for some fun!", "You have 3 minutes.", START_MESSAGE_TIME);
		if (!session.roundsActive)
		{
			session.roundsActive = true;
			spawnRound(player);
			if (_populationCheckRunning.compareAndSet(false, true))
			{
				_populationCheckFuture = ThreadPool.schedule(this::onPopulationCheck, POPULATION_CHECK_DELAY);
			}
		}
	}
	
	/**
	 * Teleports the player to an exact location without GeoEngine Z adjustment.
	 */
	private void teleportExact(Player player, Location loc, Instance instance)
	{
		if ((instance != null) && player.isMounted())
		{
			player.dismount();
		}
		// setFlying prevents GeoEngine from altering the instance Z
		player.setFlying(true);
		try
		{
			player.teleToLocation(loc, instance);
		}
		finally
		{
			player.setFlying(false);
		}
	}
	
	private Player getGardenOwner(Npc nymph)
	{
		final NymphState state = (nymph == null) ? null : _nymphs.get(nymph.getObjectId());
		return ((state == null) || (state.ownerId == 0)) ? null : World.getPlayer(state.ownerId);
	}
	
	private List<Npc> getPlayerNymphs(Player player)
	{
		final List<Npc> result = new ArrayList<>();
		final GardenSession session = session(player);
		if ((session == null) || (session.instance == null))
		{
			return result;
		}
		for (NymphState state : session.nymphs.values())
		{
			final Npc nymph = state.npc;
			if ((nymph != null) && !nymph.isDecayed() && (nymph.getInstanceId() == session.instance.getId()))
			{
				result.add(nymph);
			}
		}
		return result;
	}
	
	private boolean isInGarden(Player player)
	{
		final GardenSession session = session(player);
		if ((session == null) || (session.instance == null))
		{
			return false;
		}
		if (InstanceManager.getInstance().getInstance(session.instance.getId()) == null)
		{
			return false;
		}
		return player.getInstanceId() == session.instance.getId();
	}
	
	/**
	 * Cancels all Nymph timers, removes its state, and deletes the NPC.
	 */
	private void removeNymph(Npc nymph)
	{
		if (nymph == null)
		{
			return;
		}
		cancelScriptTimer("NYMPH_EXPIRE", nymph, null);
		cancelScriptTimer("NYMPH_CLOCK", nymph, null);
		cancelScriptTimer("NYMPH_TITLE", nymph, null);
		cancelScriptTimer("STAR_EXPIRE", nymph, null);
		cancelScriptTimer("RED_ADENA", nymph, null);
		final NymphState removed = _nymphs.remove(nymph.getObjectId());
		if ((removed != null) && (removed.ownerId != 0))
		{
			final GardenSession owner = _sessions.get(removed.ownerId);
			if (owner != null)
			{
				owner.nymphs.remove(nymph.getObjectId());
			}
		}
		nymph.deleteMe();
	}
	
	/**
	 * Stops garden rounds and clears active Nymphs without destroying the instance.
	 */
	private void stopPlayerGarden(Player player)
	{
		final GardenSession session = session(player);
		if (session == null)
		{
			return;
		}
		session.roundsActive = false;
		session.respawnQueue.clear();
		for (Npc nymph : getPlayerNymphs(player))
		{
			removeNymph(nymph);
		}
	}
	
	/**
	 * Ends and cleans up the garden session, Nymphs, and instance.
	 */
	private void destroySession(int playerId)
	{
		final GardenSession session = _sessions.remove(playerId);
		if (session == null)
		{
			return;
		}
		cancelFuture(session.introFuture);
		cancelFuture(session.sessionEndFuture);
		cancelFuture(session.exitFuture);
		for (NymphState state : new ArrayList<>(session.nymphs.values()))
		{
			if (state.npc != null)
			{
				removeNymph(state.npc);
			}
		}
		if (session.instance != null)
		{
			for (NymphState state : new ArrayList<>(_nymphs.values()))
			{
				if ((state.npc != null) && (state.npc.getInstanceId() == session.instance.getId()))
				{
					removeNymph(state.npc);
				}
			}
			session.instance.destroy();
		}
	}
	
	public String enterGarden(Player player)
	{
		final Item weapon = player.getActiveWeaponInstance();
		final boolean hasBrush = (weapon != null) && ((weapon.getId() == BRUSH_FAIRY) || (weapon.getId() == BRUSH_WITCH));
		if ((player.getLevel() < MIN_LEVEL) || !hasBrush)
		{
			return "34814-deny.htm";
		}
		// Creates a per-player instance for the garden session, reused on reconnect.
		GardenSession session = session(player);
		if ((session != null) && (session.instance != null) && (session.disconnectTime != 0) && ((System.currentTimeMillis() - session.disconnectTime) <= 60000))
		{
			session.disconnectTime = 0;
			teleportExact(player, PLAYER_SPAWN, session.instance);
			resumeInsideGarden(player, session); // Intro restarts if the player returns from disconnect
			return null;
		}
		if (InstanceManager.getInstance().getInstanceTime(player, INSTANCE_TEMPLATE_ID) > 0)
		{
			return "34814-deny.htm";
		}
		if (session != null)
		{
			destroySession(player.getObjectId());
		}
		final Instance instance = InstanceManager.getInstance().createInstance(INSTANCE_TEMPLATE_ID, player);
		if (instance == null)
		{
			return null;
		}
		instance.setDuration(-1);
		instance.addAllowed(player);
		instance.setReenterTime();
		session = new GardenSession();
		session.instance = instance;
		session.exitLoc = new Location(player.getX(), player.getY(), player.getZ(), player.getHeading());
		_sessions.put(player.getObjectId(), session);
		teleportExact(player, PLAYER_SPAWN, instance);
		// Clears previous event buff on entry and resets progression.
		player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, SKILL_BUFF);
		player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, SKILL_WORLD);
		updatePlayerScreenEffect(player);
		
		session.points = 0; // Resets the session points. The 3 min session only starts AFTER the intros
		session.enterTime = System.currentTimeMillis();
		if (_gardenWatchRunning.compareAndSet(false, true))
		{
			_gardenWatchFuture = ThreadPool.schedule(this::onGardenWatch, 2000);
		}
		session.introFuture = ThreadPool.schedule(() -> onIntro(player, STR_WELCOME, INTRO_WELCOME_TIME, 1), INTRO_WELCOME_DELAY);
		return null;
	}
	
	/**
	 * End of a player's session (3 min)
	 */
	private void endSession(Player player)
	{
		final GardenSession session = session(player);
		if ((player == null) || (session == null) || (session.instance == null))
		{
			if (player != null)
			{
				stopPlayerGarden(player);
			}
			return;
		}
		
		if (!session.ended.compareAndSet(false, true))
		{
			return;
		}
		session.sessionEnd = 0;
		session.exitTime = System.currentTimeMillis() + INSTANCE_EXIT_TIME;
		clearPlayerScreenEffect(player);
		hideSessionTimer(player);
		
		final Instance instance = session.instance;
		addSpawn(ANNIE_END, GARDEN_CENTER.getX(), GARDEN_CENTER.getY(), GARDEN_CENTER.getZ(), 0, false, 0, false, (instance != null) ? instance.getId() : 0);
		session.exitFuture = ThreadPool.schedule(() -> leaveIfOnline(player), INSTANCE_EXIT_TIME);
		
		final int points = pointsOf(player);
		sendCenteredTwoLineMessage(player, player.getName() + " earns " + points + " point(s)!", "Talk to Annie to get your reward!", 5000);
		stopPlayerGarden(player);
	}
	
	/**
	 * Exchanges earned points for EXP/SP and event buff (end-of-session Annie).
	 */
	private String claimRewards(Npc npc, Player player)
	{
		final GardenSession session = session(player);
		
		if ((npc == null) || (npc.getId() != ANNIE_END) || (session == null) || session.claimed.get() || session.roundsActive || (session.exitTime == 0) || !isInGarden(player))
		{
			return null;
		}
		if (!session.claimed.compareAndSet(false, true))
		{
			return null;
		}
		final int points;
		synchronized (session)
		{
			points = session.points;
			session.points = 0;
			session.buffLevel = 0;
		}
		final int buffLevel = getBuffLevel(points);
		if (buffLevel <= 0)
		{
			return leaveGarden(player);
		}
		player.addExpAndSp(TIER_EXP[buffLevel - 1], TIER_SP[buffLevel - 1]);
		applyEventBuff(player, buffLevel);
		cancelFuture(session.exitFuture);
		session.exitFuture = ThreadPool.schedule(() -> leaveIfOnline(player), 7000);
		session.exitTime = System.currentTimeMillis() + 7000;
		final NpcHtmlMessage html = new NpcHtmlMessage(npc.getObjectId());
		final String content = getHtm(player, "34815-02.htm");
		if (content != null)
		{
			html.setHtml(content);
			player.sendPacket(html);
		}
		return null;
	}
	
	private void leaveIfOnline(Player player)
	{
		if (player.isOnline())
		{
			leaveGarden(player);
		}
	}
	
	private String leaveGarden(Player player)
	{
		if (player == null)
		{
			return null;
		}
		final GardenSession leaving = session(player);
		final Location exitLoc = ((leaving != null) && (leaving.exitLoc != null)) ? leaving.exitLoc : ANNIE_CITY_EXIT_LOC;
		clearPlayerScreenEffect(player);
		hideSessionTimer(player);
		stopPlayerGarden(player);
		teleportExact(player, exitLoc, null);
		destroySession(player.getObjectId());
		return null;
	}
	
	/**
	 * Returns the buff 62376 level for the given point total (0 = no buff).
	 */
	private int getBuffLevel(int points)
	{
		int level = 0;
		for (int i = 0; i < POINTS_MIN.length; i++)
		{
			if (points >= POINTS_MIN[i])
			{
				level = i + 1;
			}
			else
			{
				break;
			}
		}
		return level;
	}
	
	/**
	 * Spawns a round of Nymphs at random valid positions in the garden.
	 */
	private void spawnRound(Player player)
	{
		for (int i = 0; i < POPULATION_TARGET; i++)
		{
			spawnNymph(player);
		}
	}
	
	private void placeStar(Npc nymph)
	{
		final NymphState state = _nymphs.get(nymph.getObjectId());
		if (state != null)
		{
			synchronized (state)
			{
				state.star = true;
			}
		}
		nymph.getEffectList().startAbnormalVisualEffect(STAR_EFFECT);
		nymph.broadcastInfo();
		applyLuckyStar(nymph);
		cancelScriptTimer("STAR_EXPIRE", nymph, null);
		startScriptTimer("STAR_EXPIRE", STAR_TIME, nymph, null);
	}
	
	/**
	 * Rolls Lucky Star chance on a newly spawned or color-changed Nymph.
	 */
	private void rollStar(Npc nymph)
	{
		final NymphState state = (nymph == null) ? null : _nymphs.get(nymph.getObjectId());
		if (state != null)
		{
			synchronized (state)
			{
				if (!state.star && (state.color != STATE_GOLDEN) && (getRandom(100) < STAR_CHANCE))
				{
					placeStar(nymph);
				}
			}
		}
	}
	
	private void clearStarNymphIf(Npc nymph)
	{
		final NymphState state = (nymph == null) ? null : _nymphs.get(nymph.getObjectId());
		if (state == null)
		{
			return;
		}
		synchronized (state)
		{
			if (!state.star)
			{
				return;
			}
			state.star = false;
		}
		cancelScriptTimer("STAR_EXPIRE", nymph, null);
		nymph.getEffectList().stopAbnormalVisualEffect(STAR_EFFECT);
		removeLuckyStar(nymph);
	}
	
	/**
	 * Spawns a Nymph at a random valid position within the garden radius.
	 */
	private void spawnNymph(Player player)
	{
		if (player == null)
		{
			return;
		}
		// Minimum distance of 100 between Nymphs
		int x = GARDEN_CENTER.getX();
		int y = GARDEN_CENTER.getY();
		final int z = GARDEN_CENTER.getZ();
		for (int attempt = 0; attempt < 5; attempt++)
		{
			final double angle = getRandom(360) * Math.PI / 180.0;
			final double dist = getRandom(SPAWN_RADIUS);
			x = GARDEN_CENTER.getX() + (int) (Math.cos(angle) * dist);
			y = GARDEN_CENTER.getY() + (int) (Math.sin(angle) * dist);
			boolean tooClose = false;
			for (Npc other : getPlayerNymphs(player))
			{
				if ((other != null) && other.isInsideRadius2D(x, y, z, MIN_SPAWN_DISTANCE))
				{
					tooClose = true;
					break;
				}
			}
			if (!tooClose)
			{
				break;
			}
		}
		spawnNymphAt(player, x, y, z);
	}
	
	/**
	 * Spawns a Nymph at the given location and schedules its clock and expire timers.
	 */
	private void spawnNymphAt(Player player, int x, int y, int z)
	{
		if (player == null)
		{
			return;
		}
		final GardenSession session = session(player);
		final Instance instance = (session == null) ? null : session.instance;
		final int instanceId = (instance != null) ? instance.getId() : 0;
		final Npc nymph = addSpawn(NYMPH, x, y, z, getRandom(65535), false, 0, false, instanceId);
		if (nymph == null)
		{
			return;
		}
		final NymphState spawnedState = new NymphState(nymph, STATE_GREEN);
		spawnedState.ownerId = player.getObjectId();
		_nymphs.put(nymph.getObjectId(), spawnedState);
		if (session != null)
		{
			session.nymphs.put(nymph.getObjectId(), spawnedState);
		}
		// Prevents chat window on double-click
		nymph.setTalkable(false);
		
		// Spawns Green (85%) or Yellow (15%).
		final int startColor = (getRandom(100) < YELLOW_SPAWN_CHANCE) ? STATE_YELLOW : STATE_GREEN;
		setNymphColor(nymph, startColor);
		// Clock (62371) appears 3s after spawn
		scheduleClock(nymph);
		// Nymph expiration timer.
		startScriptTimer("NYMPH_EXPIRE", NYMPH_TIME_NORMAL, nymph, null);
		rollStar(nymph);
	}
	
	/**
	 * Transforms a Nymph into a Golden Nymph (7s duration, no clock).
	 */
	private void transformToGolden(Npc nymph)
	{
		if (nymph == null)
		{
			return;
		}
		setNymphColor(nymph, STATE_GOLDEN);
		// Golden Nymph does not carry Lucky Star
		clearStarNymphIf(nymph);
		// Golden Nymph has no clock
		cancelClock(nymph);
		applyGoldenAppearance(nymph);
		cancelScriptTimer("NYMPH_EXPIRE", nymph, null);
		startScriptTimer("NYMPH_EXPIRE", NYMPH_TIME_GOLDEN, nymph, null);
	}
	
	private void applyGoldenAppearance(Npc nymph)
	{
		final Skill appearance = HOLDER_GOLDEN_APPEARANCE.getSkill();
		if (appearance == null)
		{
			return;
		}
		final Player owner = getGardenOwner(nymph);
		final GardenSession session = session(owner);
		if ((session == null) || (session.instance == null))
		{
			return;
		}
		for (Player player : session.instance.getPlayers())
		{
			if ((player != null) && (player.calculateDistance2D(nymph) <= 1500))
			{
				appearance.applyEffects(nymph, player);
				player.broadcastPacket(new MagicSkillUse(nymph, player, SKILL_GOLDEN_APPEARANCE, 1, 0, 0));
			}
		}
	}
	
	/**
	 * Displays the return clock abnormal effect on Green/Yellow Nymphs.
	 */
	private void applyClock(Npc nymph)
	{
		if (nymph == null)
		{
			return;
		}
		final Skill clock = HOLDER_TIME_TO_RETURN.getSkill();
		if (clock != null)
		{
			clock.applyEffects(nymph, nymph);
		}
		nymph.broadcastPacket(new MagicSkillUse(nymph, nymph, SKILL_TIME_TO_RETURN, 1, 7000, 0));
	}
	
	private void applyLuckyStar(Npc nymph)
	{
		if (nymph == null)
		{
			return;
		}
		final Skill star = HOLDER_LUCKY_STAR.getSkill();
		if (star != null)
		{
			star.applyEffects(nymph, nymph);
		}
		nymph.broadcastPacket(new MagicSkillUse(nymph, nymph, SKILL_LUCKY_STAR, 1, STAR_TIME, 0));
	}
	
	private void removeLuckyStar(Npc nymph)
	{
		if (nymph == null)
		{
			return;
		}
		nymph.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, SKILL_LUCKY_STAR);
	}
	
	/**
	 * Schedules the return clock 3s after a Nymph color change.
	 */
	private void scheduleClock(Npc nymph)
	{
		if (nymph == null)
		{
			return;
		}
		cancelScriptTimer("NYMPH_CLOCK", nymph, null);
		startScriptTimer("NYMPH_CLOCK", CLOCK_DELAY, nymph, null);
	}
	
	/**
	 * Cancels any pending return clock timer for the Nymph.
	 */
	private void cancelClock(Npc nymph)
	{
		if (nymph == null)
		{
			return;
		}
		cancelScriptTimer("NYMPH_CLOCK", nymph, null);
	}
	
	/**
	 * Updates the Nymph's display effect and title for the given color state.
	 */
	private void setNymphColor(Npc nymph, int state)
	{
		if (nymph == null)
		{
			return;
		}
		final NymphState nymphState = _nymphs.computeIfAbsent(nymph.getObjectId(), id -> new NymphState(nymph, state));
		synchronized (nymphState)
		{
			nymphState.color = state;
			nymphState.colorTime = System.currentTimeMillis();
		}
		nymph.setDisplayEffect(state);
		switch (state)
		{
			case STATE_GREEN:
			{
				nymph.setTitle("Green");
				break;
			}
			case STATE_YELLOW:
			{
				nymph.setTitle("Yellow");
				break;
			}
			case STATE_RED:
			{
				nymph.setTitle("Red");
				break;
			}
			case STATE_GOLDEN:
			{
				nymph.setTitle("Golden");
				break;
			}
			default:
			{
				nymph.setTitle("");
				break;
			}
		}
		nymph.broadcastInfo();
		startScriptTimer("NYMPH_TITLE", 500, nymph, null);
	}
	
	/**
	 * Removes a stuck Nymph whose expire timer failed, granting crate chance without point refund.
	 */
	private void removeStuckNymph(Npc nymph)
	{
		final NymphState state = (nymph == null) ? null : _nymphs.get(nymph.getObjectId());
		if (state == null)
		{
			return;
		}
		final int color;
		synchronized (state)
		{
			color = state.color;
		}
		giveCrateOnDisappear(nymph, color);
		final Player owner = (color == STATE_GOLDEN) ? getGardenOwner(nymph) : null;
		removeNymph(nymph);
		if (owner != null)
		{
			updatePlayerScreenEffect(owner); // Gold left: back to the tier.
		}
	}
	
	/**
	 * Handles Nymph expiration: Yellow regresses to Green; others grant crate chance and despawn.
	 */
	private void expireNymph(Npc nymph)
	{
		if ((nymph == null) || nymph.isDecayed())
		{
			return;
		}
		final NymphState state = _nymphs.get(nymph.getObjectId());
		if (state == null)
		{
			return;
		}
		Player goldenOwner = null;
		synchronized (state)
		{
			if (state.color == STATE_YELLOW)
			{
				// Yellow expired: regresses to Green without refunding points.
				setNymphColor(nymph, STATE_GREEN);
				scheduleClock(nymph);
				startScriptTimer("NYMPH_EXPIRE", NYMPH_TIME_NORMAL, nymph, null);
			}
			else
			{
				// Green/Red/Golden expired: despawns (crate only from Red).
				final boolean wasGolden = (state.color == STATE_GOLDEN);
				giveCrateOnDisappear(nymph, state.color);
				goldenOwner = wasGolden ? getGardenOwner(nymph) : null;
				removeNymph(nymph);
			}
		}
		if (goldenOwner != null)
		{
			updatePlayerScreenEffect(goldenOwner);
		}
	}
	
	/**
	 * Handles painting when a skill hits a Nymph: blocks real damage and applies color rules.
	 * Green -> Yellow (+5) -> Red (+20), with 5% chance to transform into Golden (7s, +20 and 222,222 Adena per hit).
	 * Wrong skill deducts points, locks for ~5s, and despawns the Nymph; Red grants crate/pack and despawns.
	 */
	public DamageReturn onCreatureDamageReceived(OnCreatureDamageReceived event)
	{
		if (!(event.getTarget() instanceof Npc))
		{
			return null;
		}
		final Npc npc = (Npc) event.getTarget();
		if (npc.getId() != NYMPH)
		{
			return null; // Only event Nymph; normal damage on the rest.
		}
		if (!(event.getAttacker() instanceof Player) || (event.getSkill() == null))
		{
			return new DamageReturn(false, true, false, 0);
		}
		final Player attacker = (Player) event.getAttacker();
		final int skillId = event.getSkill().getId();
		if ((skillId != SKILL_YELLOW) && (skillId != SKILL_RED) && (skillId != SKILL_AUTUMN))
		{
			return new DamageReturn(false, true, false, 0);
		}
		final NymphState state = _nymphs.computeIfAbsent(npc.getObjectId(), id -> new NymphState(npc, STATE_GREEN));
		synchronized (state)
		{
			final long now = System.currentTimeMillis();
			if ((state.lastHitSkill == skillId) && ((now - state.lastHit) < 200))
			{
				return new DamageReturn(false, true, false, 0);
			}
			state.lastHit = now;
			state.lastHitSkill = skillId;
			if (state.locked)
			{
				return new DamageReturn(false, true, false, 0);
			}
			switch (state.color)
			{
				case STATE_GOLDEN:
				{
					paintGolden(npc, attacker);
					break;
				}
				case STATE_RED:
				{
					if (skillId != SKILL_AUTUMN)
					{
						paintRed(npc);
					}
					break;
				}
				default:
				{
					paintGreenYellow(npc, state, attacker, skillId);
					break;
				}
			}
		}
		if (session(attacker) != null)
		{
			updatePlayerScreenEffect(attacker);
		}
		return new DamageReturn(false, true, false, 0);
	}
	
	private void paintGolden(Npc npc, Player attacker)
	{
		addPoints(attacker, PTS_GOLDEN_ANY);
		giveItems(attacker, ADENA, GOLDEN_ADENA);
		if (getRandom(10000) < GOLDEN_JACKPOT_CHANCE)
		{
			giveItems(attacker, ADENA, GOLDEN_JACKPOT_ADENA);
			final ExShowScreenMessage jackpotMsg = new ExShowScreenMessage(NpcStringId.CONGRATULATIONS_S1_RECEIVES_10_BILLION_ADENA_FOR_THE_COLORFUL_NYMPHS_EVENT, ExShowScreenMessage.TOP_CENTER, 10000, true, attacker.getName());
			for (Player online : World.getPlayers())
			{
				if (online != null)
				{
					online.sendPacket(jackpotMsg);
				}
			}
		}
		attacker.broadcastPacket(new MagicSkillUse(npc, attacker, SKILL_BONUS_TIME, 1, 0, 0));
	}
	
	private void paintRed(Npc npc)
	{
		giveCrateOnDisappear(npc, STATE_RED);
		removeNymph(npc);
	}
	
	/**
	 * Handles painting a Green or Yellow Nymph (95% color advance, or wrong-paint penalty/lock).
	 */
	private void paintGreenYellow(Npc npc, NymphState state, Player attacker, int skillId)
	{
		final int color = state.color;
		int points = 0;
		int newColor = color;
		boolean regress = false;
		boolean remove = false;
		if (color == STATE_GREEN)
		{
			if (skillId == SKILL_RED)
			{
				points = PTS_GREEN_RED;
				remove = true;
			}
			else
			{
				points = (skillId == SKILL_YELLOW) ? PTS_GREEN_YELLOW : PTS_GREEN_AUTUMN;
				newColor = STATE_YELLOW;
			}
		}
		else
		{
			if (skillId == SKILL_YELLOW)
			{
				points = PTS_YELLOW_YELLOW;
				regress = true;
			}
			else
			{
				points = (skillId == SKILL_RED) ? PTS_YELLOW_RED : PTS_YELLOW_AUTUMN;
				newColor = STATE_RED;
			}
		}
		final boolean correct = (newColor != color);
		if (correct && (getRandom(100) >= PAINT_CHANGE_CHANCE))
		{
			return; // Failed the 95%: no color, no points, star stays.
		}
		final boolean alreadyYellowRewarded = (color == STATE_GREEN) && (newColor == STATE_YELLOW) && state.yellowRewarded;
		if (correct && state.star)
		{
			points *= 2;
		}
		clearStarNymphIf(npc);
		if (!alreadyYellowRewarded)
		{
			addPoints(attacker, points);
		}
		state.lastPainterId = attacker.getObjectId();
		state.hasLastPaint = true;
		if (regress || remove)
		{
			if (regress)
			{
				setNymphColor(npc, STATE_GREEN);
			}
			state.locked = true;
			cancelScriptTimer("NYMPH_EXPIRE", npc, null);
			cancelClock(npc);
			startScriptTimer("NYMPH_EXPIRE", WRONG_PAINT_TIME, npc, null);
			npc.broadcastPacket(new MagicSkillUse(npc, attacker, skillId, 1, 0, 0));
			return;
		}
		setNymphColor(npc, newColor);
		if (!alreadyYellowRewarded)
		{
			giveCrateChance(attacker, color);
		}
		if (newColor == STATE_YELLOW)
		{
			state.yellowRewarded = true;
		}
		if (getRandom(100) < GOLDEN_TRANSFORM_CHANCE)
		{
			transformToGolden(npc);
		}
		else
		{
			if (newColor == STATE_RED)
			{
				sayRedLine(npc);
				startScriptTimer("RED_ADENA", RED_ADENA_DELAY, npc, null);
				cancelClock(npc);
			}
			else
			{
				scheduleClock(npc);
			}
			cancelScriptTimer("NYMPH_EXPIRE", npc, null);
			startScriptTimer("NYMPH_EXPIRE", (newColor == STATE_RED) ? NYMPH_TIME_RED : NYMPH_TIME_PAINTED, npc, null);
			rollStar(npc); // New color can gain a star, including Red.
		}
		npc.broadcastPacket(new MagicSkillUse(npc, attacker, skillId, 1, 0, 0));
	}
	
	private void sayRedLine(Npc npc)
	{
		npc.broadcastSay(ChatType.NPC_GENERAL, RED_SAYINGS[getRandom(RED_SAYINGS.length)]);
	}
	
	/**
	 * Grants a crate/pack roll to the last painter when a Nymph disappears.
	 */
	private void giveCrateOnDisappear(Npc npc, int color)
	{
		if ((npc == null) || (color != STATE_RED))
		{
			return;
		}
		final NymphState state = _nymphs.get(npc.getObjectId());
		if (state == null)
		{
			return;
		}
		final int painterId;
		synchronized (state)
		{
			if (!state.hasLastPaint)
			{
				return; // Nobody painted her: there is no one to receive the crate.
			}
			painterId = state.lastPainterId;
		}
		final Player painter = World.getPlayer(painterId);
		if (painter == null)
		{
			return;
		}
		giveCrateChance(painter, color);
	}
	
	/**
	 * Rolls crate/pack reward for the given Nymph color.
	 */
	private void giveCrateChance(Player player, int color)
	{
		if (player == null)
		{
			return;
		}
		final int chance;
		final int crateId;
		final int packId;
		switch (color)
		{
			case STATE_GREEN:
			{
				chance = CRATE_CHANCE_GREEN;
				crateId = GREEN_CRATE;
				packId = GREEN_PACK;
				break;
			}
			case STATE_YELLOW:
			{
				chance = CRATE_CHANCE_YELLOW;
				crateId = YELLOW_CRATE;
				packId = YELLOW_PACK;
				break;
			}
			case STATE_RED:
			{
				chance = CRATE_CHANCE_RED;
				crateId = RED_CRATE;
				packId = RED_PACK;
				break;
			}
			default:
			{
				return; // Golden gives no crate (gives Adena per paint).
			}
		}
		if (getRandom(100) < chance)
		{
			if (getRandom(100) < PACK_SHARE)
			{
				giveItems(player, packId, 1);
			}
			else
			{
				giveItems(player, crateId, 1);
			}
		}
	}
	
	private void applyEventBuff(Player player, int buffLevel)
	{
		if ((player == null) || (buffLevel <= 0) || (buffLevel >= HOLDERS_BUFF.length))
		{
			return;
		}
		final Skill buff = HOLDERS_BUFF[buffLevel].getSkill();
		if (buff != null)
		{
			buff.applyEffects(player, player);
			player.broadcastPacket(new MagicSkillUse(player, player, SKILL_BUFF, buffLevel, 0, 0));
		}
	}
	
	/**
	 * Adds (or deducts) points for the player and updates buff 62376, Level-Up, and screen leaves.
	 */
	private void addPoints(Player player, int points)
	{
		if ((player == null) || (points == 0))
		{
			return;
		}
		final GardenSession session = session(player);
		if (session == null)
		{
			return;
		}
		synchronized (session)
		{
			final int total = Math.max(0, session.points + points);
			session.points = total;
			final int buffLevel = getBuffLevel(total);
			final int previousLevel = session.buffLevel;
			if (buffLevel != previousLevel)
			{
				session.buffLevel = buffLevel;
				if (buffLevel == 0)
				{
					player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, SKILL_BUFF);
				}
				else
				{
					applyEventBuff(player, buffLevel);
				}
				final int levelupLevel = (buffLevel <= TIER_GREEN_MAX) ? 1 : (buffLevel <= TIER_YELLOW_MAX) ? 2 : 3;
				final Skill levelup = (buffLevel > previousLevel) ? HOLDERS_LEVELUP[levelupLevel].getSkill() : null;
				if (levelup != null)
				{
					levelup.applyEffects(player, player);
					player.broadcastPacket(new MagicSkillUse(player, player, SKILL_LEVELUP, levelupLevel, 0, 0));
				}
			}
		}
	}
	
	private void updatePlayerScreenEffect(Player player)
	{
		if (player == null)
		{
			return;
		}
		boolean anyGolden = false;
		for (Npc nymph : getPlayerNymphs(player))
		{
			if ((nymph != null) && (colorOf(nymph) == STATE_GOLDEN))
			{
				anyGolden = true;
				break;
			}
		}
		final GardenSession session = session(player);
		final int buffLevel = (session == null) ? 0 : session.buffLevel;
		final int desiredWorld = (buffLevel <= TIER_GREEN_MAX) ? 0 : (buffLevel <= TIER_YELLOW_MAX) ? 2 : 3;
		if (player.getAffectedSkillLevel(SKILL_WORLD) != desiredWorld)
		{
			if (desiredWorld == 0)
			{
				player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, SKILL_WORLD);
			}
			else
			{
				final Skill world = HOLDERS_WORLD[desiredWorld].getSkill();
				if (world != null)
				{
					world.applyEffects(player, player);
					player.broadcastPacket(new MagicSkillUse(player, player, SKILL_WORLD, desiredWorld, 0, 0));
				}
			}
		}
		final boolean goldBuff = player.isAffectedBySkill(SKILL_GOLDEN_APPEARANCE);
		if (anyGolden && !goldBuff)
		{
			final Skill appearance = HOLDER_GOLDEN_APPEARANCE.getSkill();
			if (appearance != null)
			{
				appearance.applyEffects(player, player);
			}
		}
		else if (!anyGolden && goldBuff)
		{
			player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, SKILL_GOLDEN_APPEARANCE);
		}
	}
	
	private void clearPlayerScreenEffect(Player player)
	{
		if (player == null)
		{
			return;
		}
		player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, SKILL_WORLD);
		player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, SKILL_GOLDEN_APPEARANCE);
		player.getEffectList().stopAbnormalVisualEffect(SCREEN_GREEN, SCREEN_YELLOW, SCREEN_RED, SCREEN_GOLD);
		player.broadcastUserInfo();
	}
	
	/**
	 * Sends the 3-minute countdown UI timer via ExSendUIEvent.
	 */
	private void showSessionTimer(Player player)
	{
		player.sendPacket(new ExSendUIEvent(player, false, false, (int) (SESSION_TIME / 1000), 0, "Time left"));
	}
	
	/**
	 * TYPE_REMOVE.
	 */
	private void hideSessionTimer(Player player)
	{
		player.sendPacket(new ExSendUIEvent(player));
	}
	
	/**
	 * Broadcasts the centered session intro screen message.
	 */
	private void sendCenteredTwoLineMessage(Player player, String line1, String line2, int time)
	{
		final int diff = Math.abs(line1.length() - line2.length());
		final String pad = " ".repeat(diff);
		final String text = (line1.length() < line2.length()) ? (pad + line1 + "\n" + line2) : (line1 + "\n" + pad + line2);
		player.sendPacket(new ExShowScreenMessage(text, ExShowScreenMessage.TOP_CENTER, time, 0, false, true));
	}
	
	public static void main(String[] args)
	{
		new ColorfulNymphs();
	}
}