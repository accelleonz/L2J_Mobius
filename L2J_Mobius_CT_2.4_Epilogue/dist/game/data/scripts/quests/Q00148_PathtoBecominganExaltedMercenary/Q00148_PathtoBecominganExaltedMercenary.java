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
package quests.Q00148_PathtoBecominganExaltedMercenary;

import org.l2jmobius.gameserver.entity.actor.Npc;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.entity.clan.Clan;
import org.l2jmobius.gameserver.mechanics.script.Quest;
import org.l2jmobius.gameserver.mechanics.script.QuestState;
import org.l2jmobius.gameserver.mechanics.script.State;

import quests.Q00147_PathtoBecominganEliteMercenary.Q00147_PathtoBecominganEliteMercenary;

/**
 * Path to Becoming an Exalted Mercenary (148)
 * @author Gnacik, Mobius
 */
public class Q00148_PathtoBecominganExaltedMercenary extends Quest
{
	// NPCs
	private static final int[] MERC =
	{
		36481,
		36482,
		36483,
		36484,
		36485,
		36486,
		36487,
		36488,
		36489
	};
	
	// Items
	private static final int ELITE_CERTIFICATE = 13767;
	private static final int TOP_ELITE_CERTIFICATE = 13768;
	
	public Q00148_PathtoBecominganExaltedMercenary()
	{
		super(148, "Path to Becoming an Exalted Mercenary");
		addStartNpc(MERC);
		addTalkId(MERC);
	}
	
	@Override
	public String onEvent(String event, Npc npc, Player player)
	{
		final QuestState qs = getQuestState(player, false);
		if (qs == null)
		{
			return null;
		}
		
		String htmltext = null;
		if (event.equalsIgnoreCase("exalted-00b.htm"))
		{
			if (qs.isCreated() && !hasQuestItems(player, ELITE_CERTIFICATE))
			{
				giveItems(player, ELITE_CERTIFICATE, 1);
				htmltext = event;
			}
		}
		else if (event.equalsIgnoreCase("exalted-02.htm"))
		{
			htmltext = event;
		}
		else if (event.equalsIgnoreCase("exalted-03.htm"))
		{
			if (qs.isCreated() && hasQuestItems(player, ELITE_CERTIFICATE))
			{
				qs.startQuest();
				htmltext = event;
			}
		}
		
		return htmltext;
	}
	
	@Override
	public String onTalk(Npc npc, Player player)
	{
		final QuestState qs = getQuestState(player, true);
		String htmltext = getNoQuestMsg(player);
		switch (qs.getState())
		{
			case State.CREATED:
			{
				final QuestState prev = player.getQuestState(Q00147_PathtoBecominganEliteMercenary.class.getSimpleName());
				final Clan clan = player.getClan();
				if ((clan != null) && (clan.getCastleId() > 0))
				{
					htmltext = "castle.htm";
				}
				else if (hasQuestItems(player, ELITE_CERTIFICATE))
				{
					htmltext = "exalted-01.htm";
				}
				else
				{
					if ((prev != null) && prev.isCompleted())
					{
						htmltext = "exalted-00a.htm";
					}
					else
					{
						htmltext = "exalted-00.htm";
					}
				}
				break;
			}
			case State.STARTED:
			{
				if (qs.getCond() < 4)
				{
					htmltext = "exalted-04.htm";
				}
				else if (qs.isCond(4))
				{
					takeItems(player, ELITE_CERTIFICATE, -1);
					giveItems(player, TOP_ELITE_CERTIFICATE, 1);
					qs.exitQuest(false);
					htmltext = "exalted-05.htm";
				}
				break;
			}
			case State.COMPLETED:
			{
				htmltext = getAlreadyCompletedMsg(player);
				break;
			}
		}
		
		return htmltext;
	}
}
