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
package quests.Q00174_SupplyCheck;

import org.l2jmobius.gameserver.entity.actor.Npc;
import org.l2jmobius.gameserver.entity.actor.Player;
import org.l2jmobius.gameserver.managers.ScriptManager;
import org.l2jmobius.gameserver.mechanics.script.Quest;
import org.l2jmobius.gameserver.mechanics.script.QuestState;
import org.l2jmobius.gameserver.mechanics.script.State;
import org.l2jmobius.gameserver.network.NpcStringId;

import ai.others.NewbieGuide.NewbieGuide;

/**
 * Supply Check (174)
 * @author Mobius
 */
public class Q00174_SupplyCheck extends Quest
{
	// NPCs
	private static final int CASCA = 32139;
	private static final int ERINU = 32164;
	private static final int NIKA = 32167;
	private static final int BENIS = 32170;
	private static final int MARCELA = 32173;
	
	// Items
	private static final int WAREHOUSE_MANIFEST = 9792;
	private static final int GROCERY_STORE_MANIFEST = 9793;
	private static final int WEAPON_SHOP_MANIFEST = 9794;
	private static final int SUPPLY_REPORT = 9795;
	private static final int[] REWARD =
	{
		23, // Wooden Breastplate
		43, // Wooden Helmet
		49, // Gloves
		2386, // Wooden Gaiters
		37, // Leather Shoes
	};
	
	// Misc
	private static final int MIN_LEVEL = 2;
	private static final int GUIDE_MISSION = 41;
	
	public Q00174_SupplyCheck()
	{
		super(174);
		addStartNpc(MARCELA);
		addTalkId(MARCELA, BENIS, NIKA, ERINU, CASCA);
		registerQuestItems(WAREHOUSE_MANIFEST, GROCERY_STORE_MANIFEST, WEAPON_SHOP_MANIFEST, SUPPLY_REPORT);
	}
	
	@Override
	public String onEvent(String event, Npc npc, Player player)
	{
		final QuestState qs = getQuestState(player, false);
		if ((qs == null) || !event.equals("zerstorer_morsell_q0174_04.html") || !qs.isCreated())
		{
			return null;
		}
		
		qs.startQuest();
		return event;
	}
	
	@Override
	public String onTalk(Npc npc, Player player)
	{
		final QuestState qs = getQuestState(player, true);
		String htmltext = getNoQuestMsg(player);
		switch (npc.getId())
		{
			case MARCELA:
			{
				switch (qs.getState())
				{
					case State.CREATED:
					{
						htmltext = (player.getLevel() >= MIN_LEVEL) ? "zerstorer_morsell_q0174_01.html" : "zerstorer_morsell_q0174_02.html";
						break;
					}
					case State.STARTED:
					{
						switch (qs.getCond())
						{
							case 1:
							{
								htmltext = "zerstorer_morsell_q0174_05.html";
								break;
							}
							case 2:
							{
								if (hasQuestItems(player, WAREHOUSE_MANIFEST))
								{
									takeItems(player, WAREHOUSE_MANIFEST, -1);
									qs.setCond(3, true);
									htmltext = "zerstorer_morsell_q0174_06.html";
								}
								break;
							}
							case 3:
							{
								htmltext = "zerstorer_morsell_q0174_07.html";
								break;
							}
							case 5:
							{
								htmltext = "zerstorer_morsell_q0174_09.html";
								break;
							}
							case 6:
							{
								if (hasQuestItems(player, WEAPON_SHOP_MANIFEST))
								{
									takeItems(player, WEAPON_SHOP_MANIFEST, -1);
									giveItems(player, SUPPLY_REPORT, 1);
									qs.setCond(7, true);
									htmltext = "zerstorer_morsell_q0174_10.html";
								}
								break;
							}
							case 7:
							{
								htmltext = "zerstorer_morsell_q0174_11.html";
								break;
							}
							// Retail: Nika's manifest already completes the check.
							case 4:
							case 8:
							{
								takeItems(player, GROCERY_STORE_MANIFEST, -1);
								for (int itemId : REWARD)
								{
									giveItems(player, itemId, 1);
								}
								
								// Newbie Guide.
								final Quest newbieGuide = ScriptManager.getInstance().getScript(NewbieGuide.class.getSimpleName());
								if (newbieGuide != null)
								{
									final QuestState newbieGuideQs = newbieGuide.getQuestState(player, true);
									if (!haveNRMemo(newbieGuideQs, GUIDE_MISSION))
									{
										setNRMemo(newbieGuideQs, GUIDE_MISSION);
										setNRMemoState(newbieGuideQs, GUIDE_MISSION, 1);
										showOnScreenMsg(player, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE, 2, 5000);
									}
									else if ((getNRMemoState(newbieGuideQs, GUIDE_MISSION) % 10) != 1)
									{
										setNRMemo(newbieGuideQs, GUIDE_MISSION);
										setNRMemoState(newbieGuideQs, GUIDE_MISSION, getNRMemoState(newbieGuideQs, GUIDE_MISSION) + 1);
										showOnScreenMsg(player, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE, 2, 5000);
									}
								}
								
								addExpAndSp(player, 5672, 446);
								giveAdena(player, 2466, true);
								qs.exitQuest(false, true);
								htmltext = "zerstorer_morsell_q0174_12.html";
								break;
							}
						}
						break;
					}
					case State.COMPLETED:
					{
						htmltext = getAlreadyCompletedMsg(player);
						break;
					}
				}
				break;
			}
			case BENIS:
			{
				if (qs.isCond(1))
				{
					giveItems(player, WAREHOUSE_MANIFEST, 1);
					qs.setCond(2, true);
					htmltext = "warehouse_keeper_benis_q0174_01.html";
				}
				else if (qs.isCond(2))
				{
					htmltext = "warehouse_keeper_benis_q0174_02.html";
				}
				else if (qs.isStarted())
				{
					htmltext = "warehouse_keeper_benis_q0174_03.html";
				}
				break;
			}
			case NIKA:
			{
				if (qs.isCond(3))
				{
					giveItems(player, GROCERY_STORE_MANIFEST, 1);
					qs.setCond(4, true);
					htmltext = "trader_neagel_q0174_02.html";
				}
				else if (qs.isCond(4))
				{
					htmltext = "trader_neagel_q0174_03.html";
				}
				else
				{
					htmltext = qs.isStarted() ? "trader_neagel_q0174_04.html" : "trader_neagel_q0174_01.html";
				}
				break;
			}
			case ERINU:
			{
				if (qs.isCond(5))
				{
					giveItems(player, WEAPON_SHOP_MANIFEST, 1);
					qs.setCond(6, true);
					htmltext = "trader_erinu_q0174_02.html";
				}
				else if (qs.isCond(6))
				{
					htmltext = "trader_erinu_q0174_03.html";
				}
				else
				{
					htmltext = qs.isStarted() ? "trader_erinu_q0174_04.html" : "trader_erinu_q0174_01.html";
				}
				break;
			}
			case CASCA:
			{
				if (qs.isCond(7) && hasQuestItems(player, SUPPLY_REPORT))
				{
					takeItems(player, SUPPLY_REPORT, -1);
					qs.setCond(8, true);
					htmltext = "subelder_casca_q0174_02.html";
				}
				else if (qs.isCond(8))
				{
					htmltext = "subelder_casca_q0174_03.html";
				}
				else if (qs.isStarted())
				{
					htmltext = "subelder_casca_q0174_01.html";
				}
				break;
			}
		}
		
		return htmltext;
	}
}
