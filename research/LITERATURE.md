# Literature review for Behavioral

An annotated bibliography for a Minecraft 1.7.10 entity AI framework. Entries are grouped by the part of the
framework they inform. Each one gives the source, what it shows, and what Behavioral should take from it.
`FRAMEWORK_BRIEF.md` turns these takeaways into design rules.

Most entries are peer-reviewed papers, theses or academic books. Entries marked *(practitioner)* are GDC talks
or Game AI Pro chapters. They aren't peer-reviewed, but they record how shipped games solved the same problems
and are cited throughout the academic literature. Game AI Pro chapters are free at
[gameaipro.com](https://www.gameaipro.com/).

Each citation was checked against its publisher, an index such as dblp or Semantic Scholar, or the paper
itself before being listed. Where a takeaway goes beyond what the source states, it is phrased as our inference.

---

## 1. Overall shape: layered artificial creatures

**Nathan, R., Getz, W. M., Revilla, E., et al. (2008). A movement ecology paradigm for unifying organismal
movement research. *PNAS* 105(49), 19052–19059.** [doi:10.1073/pnas.0800375105](https://doi.org/10.1073/pnas.0800375105)
Splits any organism's movement into four parts: *internal state* (why move), *navigation capacity* (where to
move), *motion capacity* (how to move) and *external factors* (the environment).
**Takeaway:** use these four parts as the top-level module boundaries. Every bug class in MobRewind sits where
two of them were tangled together, for example motion code deciding where to go or the decision layer
writing velocity.

**Tu, X., & Terzopoulos, D. (1994). Artificial fishes: physics, locomotion, perception, behavior.
*SIGGRAPH '94*, 43–50.** [doi:10.1145/192161.192170](https://doi.org/10.1145/192161.192170)
A complete artificial animal: motor controllers, perception, and an *intention generator* driven by habits,
mental state (hunger, fear, libido) and senses. Three of its mechanisms apply directly:
(1) a *focusser* passes only the relevant percept downstream (the most dangerous obstacle, the chosen prey);
(2) a *single-item memory* stores an interrupted intention. The paper says the fish "must have some
persistence in its intentions, otherwise it will tend to dither, perpetually switching goals". After a
collision-avoidance interrupt, it resumes mating or feeding;
(3) persistence on a target is a threshold. A predator switches prey only if the new prey is closer by more
than a margin, which can be set from "fickle" to "devoted".
**Takeaway:** build in an interrupted-intention stack and target-switch margins as framework features. Mob
code shouldn't have to reinvent them.

**Blumberg, B. (1994). Action-selection in Hamsterdam: lessons from ethology. *Proc. 3rd Int. Conf. on
Simulation of Adaptive Behavior (SAB '94)*.**
**Blumberg, B., & Galyean, T. (1995). Multi-level direction of autonomous creatures for real-time virtual
environments. *SIGGRAPH '95*, 47–54.**
**Blumberg, B. (1996). *Old Tricks, New Dogs: Ethology and Interactive Creatures*. PhD thesis, MIT Media Lab.**
Ethology-based action selection for animated animals, with behaviours competing through mutual inhibition. A
behaviour's "level of interest" falls while it runs, so a creature neither dithers nor perseverates. The 1995
paper adds outside direction at several levels: motivational ("be hungry"), task ("go there") and motor ("look
left"), all mixed with autonomous behaviour.
**Takeaway:** persistence needs a counterweight, or "never dither" turns into "never give up" (MobRewind's
"don't freeze forever on an unreachable target" patch). The multi-level direction idea fits taming, riding,
commands and scripted encounters.

**Isla, D., Burke, R., Downie, M., & Blumberg, B. (2001). A layered brain architecture for synthetic
creatures. *IJCAI 2001*, 1051–1058.** [ACM DL](https://dl.acm.org/doi/10.5555/1642194.1642235)
The MIT "C4" architecture. A creature's brain is a set of separate systems (sensory, perception, working
memory, action selection, navigation, motor) that communicate only through a shared internal blackboard.
**Takeaway:** keep subsystems separate and route their communication through a typed blackboard. The paper
reports that the architecture let a small team try alternative subsystems without rewriting the rest, which
matches our goal of swapping steering or navigation per mob.

**Isla, D., & Blumberg, B. (2002). Object persistence for synthetic creatures. *AAMAS 2002*.**
[doi:10.1145/545056.545132](https://doi.org/10.1145/545056.545132)
· [PDF](https://characters.media.mit.edu/Papers/objectPersistence.pdf)
Creatures keep beliefs about objects they can't currently perceive: last known position, confidence that
decays, and expectations about where the object went. Breaking those expectations produces surprise.
**Takeaway:** memory entries should carry a timestamp and confidence instead of being on/off. This gives
"search where the player was last seen" and "lose interest after a while" without extra code.

**Brooks, R. A. (1986). A robust layered control system for a mobile robot. *IEEE Journal of Robotics and
Automation* 2(1), 14–23.**
Subsumption architecture: layers of competence, where higher layers suppress or inhibit lower layers' outputs.
Low layers such as obstacle avoidance keep working even when higher layers fail.
**Takeaway:** add a reflex/safety layer that always runs and can override everything (beached, in lava,
suffocating, stuck). MobRewind does this ad hoc in each mob, for example the Colossoteus "highest priority:
escape shallows" branch.

**Grand, S., Cliff, D., & Malhotra, A. (1997). Creatures: artificial life autonomous software agents for home
entertainment. *Proc. 1st Int. Conf. on Autonomous Agents*, 22–29.**
Commercial game creatures with simulated biochemistry (drives as chemical levels) feeding a neural decision
network.
**Takeaway:** shows that numeric drives (hunger, fatigue, fear) produce believable time budgets with very
little scripting. This supports a drive layer as an optional module.

---

## 2. Action selection and persistence (anti-dithering)

This is the most important section for MobRewind: phase chatter, yaw flip-flop and target thrashing all trace
back to action selection with no hysteresis.

**McFarland, D. J., & Sibly, R. M. (1975). The behavioural final common path. *Phil. Trans. R. Soc. B*
270(907), 265–293.**
Animals have one body. Whatever competes internally must end up in one "final common path" to the muscles.
**Takeaway:** the body (yaw, velocity, jump, head) is a shared resource that exactly one arbiter writes per
tick. This is the biological form of MobRewind's "single yaw owner" rule.

**Ludlow, A. R. (1976). The behaviour of a model animal. *Behaviour* 58, 131–172.**
A model in which the active behaviour inhibits its competitors until another one exceeds that inhibition,
and then takes over and inhibits the rest in turn.
**Takeaway:** the incumbent behaviour gets a bonus that a challenger must overcome. This is the classic
mechanism for decisive switching.

**Houston, A., & Sumida, B. (1985). A positive feedback model for switching between two activities.
*Animal Behaviour* 33, 315–325.**
Positive feedback (doing an activity briefly raises its own priority) cuts down switching between competing
activities, and is analysed against switching costs.
**Takeaway:** the inertia bonus should depend on a switching cost. Expensive switches, like surfacing a
leviathan or landing a flyer, deserve more inertia than cheap ones like changing gaze.

**Tyrrell, T. (1993). *Computational Mechanisms for Action Selection*. PhD thesis, University of Edinburgh.**
A systematic comparison of action-selection mechanisms (drive-based, Maes networks, hierarchical,
free-flow hierarchies) in a simulated animal environment. Free-flow hierarchies, where every candidate action
gathers weighted votes and nothing is decided until the bottom, performed best. Tyrrell also lists
requirements for action selection, including persistence, opportunism and compromise actions.
**Takeaway:** the requirements list works as a checklist for our selector. *Compromise* (an action that
serves two goals at once, like fleeing toward food) can only come from combining preferences. Picking a
winner and then executing it can't produce it, which motivates the context-map steering in §4.

**Maes, P. (1989). How to do the right thing. *Connection Science* 1(3), 291–323.**
Spreading-activation networks for action selection, with explicit parameters trading goal-orientation
against situation-orientation and adaptivity against bias.
**Takeaway:** read it mainly for the trade-off framing. The networks are hard to tune, so we shouldn't build
on them directly.

**Redgrave, P., Prescott, T. J., & Gurney, K. (1999). The basal ganglia: a vertebrate solution to the
selection problem? *Neuroscience* 89(4), 1009–1023.**
**Prescott, T. J., Bryson, J. J., & Seth, A. K. (2007). Modelling natural action selection. *Phil. Trans.
R. Soc. B* 362(1485), 1521–1529.**
Treats action selection as a central "switch" that resolves conflicts over shared motor resources. Good
selection should be clean (the winner gets the whole resource) and decisive (no oscillating near ties).
**Takeaway:** these are the formal acceptance criteria for our arbiters. *Clean* means no half-blended yaw
from two goals; *decisive* means no chatter when two scores are near equal.

**Lloyd, K., & Dayan, P. (2018). Interrupting behaviour: minimizing decision costs via temporal commitment
and low-level interrupts. *PLoS Computational Biology* 14(1), e1005916.**
[PMC5786335](https://pmc.ncbi.nlm.nih.gov/articles/PMC5786335/)
When deciding is costly, the near-optimal policy is to commit to a temporally extended action and watch a
few cheap signals. When one of them crosses a threshold, a low-level interrupt fires. A simple threshold
policy performs almost as well as constant re-optimisation.
**Takeaway:** each running activity declares its interrupt conditions, such as a threat closer than N blocks
or health under X. The selector re-scores fully only on interrupts, on completion or on a slow timer. This
is cheaper and more stable than re-scoring every tick.

**Sutton, R. S., Precup, D., & Singh, S. (1999). Between MDPs and semi-MDPs: a framework for temporal
abstraction in reinforcement learning. *Artificial Intelligence* 112(1–2), 181–211.**
The "options" formalism: a temporally extended action has an initiation set, an internal policy and a
termination condition.
**Takeaway:** a clean formal shape for an activity: `canStart`, `tick`, `shouldTerminate`. It maps one-to-one
onto modern Minecraft `Goal` (`canUse`/`tick`/`canContinueToUse`), which helps the backport adapters.

---

## 3. Decision structures: behaviour trees, statecharts, teleo-reactive programs, utility, planning

**Colledanchise, M., & Ögren, P. (2017). How behavior trees modularize hybrid control systems and generalize
sequential behavior compositions, the subsumption architecture, and decision trees. *IEEE Transactions on
Robotics* 33(2), 372–389.**
**Colledanchise, M., & Ögren, P. (2018). *Behavior Trees in Robotics and AI: An Introduction*. CRC Press.**
[arXiv:1709.00084](https://arxiv.org/abs/1709.00084)
Shows formally that behaviour trees generalise subsumption, decision trees and sequential composition, and
gives conditions for robustness and safety. The book's core design pattern is to place each action's
postcondition before it in a fallback, so the tree reacts when the world changes ("backchaining").
**Takeaway:** use reactive BTs for "how to carry out an activity". The postcondition-first pattern is what
turns "bandaid when X happens" into structure, for example `Fallback(InDeepWater, SwimToDeepWater)`.

**Ögren, P., & Sprague, C. I. (2022). Behavior trees in robot control systems. *Annual Review of Control,
Robotics, and Autonomous Systems* 5, 81–107.**
[Annual Reviews](https://www.annualreviews.org/content/journals/10.1146/annurev-control-042920-095314)
**Iovino, M., Scukins, E., Styrud, J., Ögren, P., & Smith, C. (2022). A survey of behavior trees in robotics
and AI. *Robotics and Autonomous Systems* 154, 104096.** [arXiv:2005.05842](https://arxiv.org/abs/2005.05842)
Recent surveys of BT theory and practice, including how BTs combine with planning and learning.
**Takeaway:** use these as the reference when deciding node semantics.

**Colledanchise, M., & Natale, L. (2021). On the implementation of behavior trees in robotics. *IEEE Robotics
and Automation Letters* 6(3), 5929–5936.** [arXiv:2106.15227](https://arxiv.org/abs/2106.15227)
Covers the implementation pitfalls: memory vs. reactive nodes, asynchronous actions, parameter passing,
blackboard scoping, and especially **halting**. When the tree stops ticking a running node, that node must
bring the system to a stable state: "a bipedal robot places both feet on the ground when the action Walk
aborts". Libraries without a halt function push abort handling into separate actions, which hurts reuse.
The paper also reports that designers find large flat blackboards hard to trace, because subtrees overwrite
each other's fields.
**Takeaway:** every running behaviour needs a guaranteed `halt()` that returns the body to a stable state,
called on pre-emption, NoAI, death and unload. The Colossoteus lunge's "withdraw to anchor" belongs in its
halt. Scope blackboard keys per subtree.

**Ghzouli, R., Berger, T., Johnsen, E. B., Wasowski, A., & Dragule, S. (2023). Behavior trees and state
machines in robotics applications. *IEEE Transactions on Software Engineering* 49(9).**
[arXiv:2208.04211](https://arxiv.org/abs/2208.04211)
**Ghzouli, R., et al. (2020). Behavior trees in action: a study of robotics applications. *SLE 2020*.**
[arXiv:2010.06256](https://arxiv.org/abs/2010.06256)
**Ghzouli, R., Horkoff, J., Strüber, D., & Wohlrab, R. (2026). Behavior trees for robotic systems: an
empirical study on practices and experiences.** [arXiv:2609.22404](https://arxiv.org/abs/2609.22404)
Empirical studies of real open-source robot code and of practitioners. BT and state-machine languages
converge on similar concepts and serve similar tasks. Practitioners report missing guidelines for granularity
and node ordering, gaps in library documentation, and a need for better design and integration tooling.
**Takeaway:** don't force one formalism. Use reactive trees for selection and small explicit state machines
for choreographed sequences such as breach, bite and withdraw. Ship authoring guidelines and inspection tools
with the framework instead of leaving them to each mob.

**Biggar, O., Zamani, M., & Shames, I. (2022). On modularity in reactive control architectures, with an
application to formal verification. *ACM Transactions on Cyber-Physical Systems* 6(2).**
[arXiv:2008.12515](https://arxiv.org/abs/2008.12515)
Unifies teleo-reactive programs, decision trees and behaviour trees as "decision structures" and defines
modules within them precisely enough to verify pieces separately.
**Takeaway:** gives the theory behind "a subtree is a reusable module". It also means a TR list, a decision
tree and a BT can share one runtime.

**Nilsson, N. J. (1994). Teleo-reactive programs for agent control. *Journal of Artificial Intelligence
Research* 1, 139–158.** [ACM DL](https://dl.acm.org/doi/10.5555/1618595.1618602)
An ordered list of `condition → action` rules, re-evaluated continuously. The first rule whose condition holds
runs. Conditions are arranged so each action makes a higher rule's condition true, and the list ends with the
goal at the top.
**Takeaway:** the simplest robust form for small mob routines. It recovers from disturbances (knockback,
being pushed out of water) because it never assumes the previous step succeeded.

**Harel, D. (1987). Statecharts: a visual formalism for complex systems. *Science of Computer Programming*
8(3), 231–274.**
Hierarchical, concurrent state machines with entry and exit actions.
**Takeaway:** exit actions are the state-machine form of BT halt. Use statecharts for multi-phase attacks and
always run exit actions on interruption.

**Bryson, J. J. (2001). *Intelligence by Design: Principles of Modularity and Coordination for Engineering
Complex Adaptive Agents*. PhD thesis, MIT.**
Behaviour-Oriented Design (BOD) and POSH reactive plans: put state in behaviour modules and keep plans as thin
reactive priority lists. Includes a development methodology for iterating on agents.
**Takeaway:** methodology for authoring mobs: put state in modules (navigation, memory) and keep plans
declarative.

*(practitioner)* **Isla, D. (2005). Handling complexity in the Halo 2 AI. GDC 2005.**
The talk that popularised behaviour trees in games. It covers impulses, stimulus behaviours and other
techniques for scaling a large hand-authored behaviour hierarchy.

*(practitioner)* **Champandard, A. J., & Dunstan, P. (2013). The Behavior Tree Starter Kit. *Game AI Pro*,
ch. 6.** [PDF](https://www.gameaipro.com/GameAIPro/GameAIPro_Chapter06_The_Behavior_Tree_Starter_Kit.pdf)
Reference implementations moving from naive object trees to data-oriented and event-driven BTs, with a
`SUSPENDED` status and observers so running nodes aren't polled.
**Takeaway:** keep the tree definition immutable and shared, and store per-entity state in a separate
instance. This matters when hundreds of mobs share one definition.

*(practitioner)* **Dill, K. (2015). Dual-utility reasoning. *Game AI Pro 2*, ch. 3.**
[PDF](https://www.gameaipro.com/GameAIPro2/GameAIPro2_Chapter03_Dual-Utility_Reasoning.pdf)
Each option has a *rank* (absolute priority category) and a *weight* (relative desirability). Choose among the
top-rank options by weighted random. This gives hard priorities plus variety.
**Takeaway:** use this for the activity selector. Rank handles "fleeing beats grazing"; weight handles which
of several equally valid idles to pick.

*(practitioner)* **Lewis, M. (2017). Choosing effective utility-based considerations. *Game AI Pro 3*, ch. 13.**
[PDF](https://www.gameaipro.com/GameAIPro3/GameAIPro3_Chapter13_Choosing_Effective_Utility-Based_Considerations.pdf)
*(practitioner)* **Mark, D. (2009). *Behavioral Mathematics for Game AI*. Course Technology;** and **Dill, K.,
& Mark, D. (2010). Improving AI decision modeling through utility theory. GDC AI Summit.**
Utility curves (response curves over normalised inputs), multiplying considerations, and compensating for the
number of factors. This became the "Infinite Axis Utility System" used in Guild Wars 2.
**Takeaway:** considerations should be small, reusable response curves (distance, health ratio, time since
last attack) and not hand-written score functions per mob.

*(practitioner)* **Orkin, J. (2006). Three states and a plan: the A.I. of F.E.A.R. GDC 2006.**
[GDC Vault](https://gdcvault.com/play/1013282/Three-States-and-a-Plan)
Goal-oriented action planning (STRIPS-style A* over actions) on top of a three-state FSM (Goto, Animate,
UseSmartObject).
*(practitioner)* **Humphreys, T. (2013). Exploring HTN planners through example. *Game AI Pro*, ch. 12.**
Hierarchical task network planning for game characters.
**Takeaway:** planning is optional. It fits multi-step chores (a crow bringing gifts, leafcutter ants
harvesting, a capuchin's tool use), not combat reflexes. Leave room for it as a node type rather than
building the core around it.

---

## 4. Command arbitration: one writer per actuator

**Pirjanian, P. (1999). Behavior coordination mechanisms: state-of-the-art. Tech. Report IRIS-99-375,
University of Southern California.**
A taxonomy of how independent behaviours share actuators. *Arbitration* picks one behaviour (priority,
state-based, winner-take-all). *Command fusion* combines outputs (voting, superposition, fuzzy, multi-objective).
**Takeaway:** use this vocabulary for the design. Vanilla 1.7.10 has neither: mutex bits arbitrate which goals
*run*, but any running goal can still write `rotationYaw`/`motionX` directly, and the last writer wins.

**Rosenblatt, J. K. (1997). DAMN: a distributed architecture for mobile navigation. *Journal of Experimental
& Theoretical AI* 9(2–3), 339–360.** [doi:10.1080/095281397147167](https://doi.org/10.1080/095281397147167)
Behaviours never command the vehicle. They *vote* over a discrete set of candidate actions (such as turn
radii), and a central arbiter sums the weighted votes and picks the best candidate. A mode manager changes the
weights. Behaviours can vote at different rates; a reflex votes every cycle while a planner votes rarely.
**Takeaway:** this is the core mechanism for our actuator channels. Picking the best voted candidate, not
averaging the vectors, avoids the "average of left and right is straight into the wall" failure.

**Arkin, R. C. (1989). Motor schema-based mobile robot navigation. *International Journal of Robotics
Research* 8(4), 92–112.**
Motor schemas output vectors that are summed. This is the command-fusion counterpart to DAMN.
**Takeaway:** vector summing is fine for soft influences such as flock cohesion, but it causes deadlocks
near obstacles (see Koren & Borenstein, §5). Use it only inside a single steering channel.

*(practitioner)* **Fray, A. (2015). Context steering: behavior-driven steering at the macro scale. *Game AI
Pro 2*, ch. 18.**
[PDF](https://www.gameaipro.com/GameAIPro2/GameAIPro2_Chapter18_Context_Steering_Behavior-Driven_Steering_at_the_Macro_Scale.pdf)
Behaviours write *context maps* (interest and danger values per heading slot) instead of a single desired
vector. The resolver masks dangerous slots and then picks the most interesting remaining one. On F1 2011 this
replaced steering behaviours, cut about 4000 lines and improved collision avoidance. The chapter explains why
weighting and priorities are only band-aids: a vector decision lacks the *context* needed to merge it.
**Takeaway:** the default steering channel should be a context map, in 2D for walkers and with a pitch ring
for swimmers and flyers. It gives Tyrrell's compromise actions for free.

*(practitioner)* **Pentheny, G. (2017). A unified theory of locomotion. *Game AI Pro 3*, ch. 18.**
[PDF](https://www.gameaipro.com/GameAIPro3/GameAIPro3_Chapter18_A_Unified_Theory_of_Locomotion.pdf)
Every movement system either *restricts* or *directs* position, velocity or acceleration. Restrictions
combine by union; directions need arbitration. Restrictions cascade downward: a forbidden position forbids
the velocities that reach it, but not the reverse.
**Takeaway:** make "restrictor" and "director" explicit types. MobRewind's Colossoteus breach failed because
a depth *restrictor* (the cruise ceiling) was a hidden shared field that clamped the lunge's *director* to
zero (`ColossoteusBrain.java:437`). As declared data, the conflict would be visible.

**Redmond, P., Castello, J., Calderón Trilla, J. M., & Kuper, L. (2025). Exploring the theory and practice of
concurrency in the entity-component-system pattern. *Proc. ACM Program. Lang.* 9(OOPSLA2), 272.**
[doi:10.1145/3763050](https://doi.org/10.1145/3763050) · [arXiv:2508.15264](https://arxiv.org/abs/2508.15264)
A formal model of ECS ("Core ECS"). Systems that write disjoint sets of components are deterministic under
any schedule. Overlapping writes lose updates; the paper's example is a collision system whose "write to the
velocity of the stationary object will be lost".
**Takeaway:** this is the formal statement of the single-writer rule: give each channel one writer and the
tick order stops mattering. It also bridges to the ECS track in §9.

---

## 5. Steering and motion control

**Reynolds, C. W. (1987). Flocks, herds, and schools: a distributed behavioral model. *SIGGRAPH '87*,
*Computer Graphics* 21(4), 25–34.**
**Reynolds, C. W. (1999). Steering behaviors for autonomous characters. *Game Developers Conference 1999*.**
[red3d.com](https://www.red3d.com/cwr/steer/gdc99/)
Seek, flee, pursue, evade, arrive, wander, path following, separation, alignment and cohesion. The 1999 paper
also proposes a three-layer split: *action selection*, *steering*, *locomotion*.
**Takeaway:** use these as the vocabulary of primitive steering behaviours. The three-layer split matches
Nathan et al.'s split in §1.

**Koren, Y., & Borenstein, J. (1991). Potential field methods and their inherent limitations for mobile robot
navigation. *Proc. IEEE ICRA 1991*.**
Shows analytically that summed attractive and repulsive fields produce trap situations (local minima), no
passage between closely spaced obstacles, and oscillation in narrow passages and near obstacles.
**Takeaway:** this is the theory behind many "jitter near walls" reports. Summed steering vectors can't be
tuned out of these failures; they need a planner or context-map resolution.

**Fox, D., Burgard, W., & Thrun, S. (1997). The dynamic window approach to collision avoidance. *IEEE Robotics
& Automation Magazine* 4(1), 23–33.**
Search only among the velocities reachable within the next interval under the agent's acceleration limits,
and score them by heading, clearance and speed.
**Takeaway:** the motion controller should pick among *reachable* velocities given the mob's turn rate and
acceleration. A leviathan then can't be told to do something it physically can't, which removes "turn first,
then thrust" special cases.

**van den Berg, J., Guy, S. J., Lin, M., & Manocha, D. (2011). Reciprocal n-body collision avoidance.
*Robotics Research (ISRR)*, Springer STAR 70, 3–19.**
ORCA: each agent takes half the responsibility for avoiding the others, which gives collision-free and
oscillation-free crowds.
**Takeaway:** use it for herds and schools (gazelle, fish), which shove each other in vanilla. It's a
velocity *restrictor* in Pentheny's sense, so it combines cleanly with the rest.

**Dubins, L. E. (1957). On curves of minimal length with a constraint on average curvature, and with
prescribed initial and terminal positions and tangents. *American Journal of Mathematics* 79(3), 497–516.**
**Coulter, R. C. (1992). Implementation of the pure pursuit path tracking algorithm. Tech. Report
CMU-RI-TR-92-01, Carnegie Mellon University.**
Shortest paths for agents with a minimum turning radius, and the standard lookahead controller for following
a path with such an agent.
**Takeaway:** large swimmers and flyers (whales, Colossoteus, eagles) are turn-limited. Pure pursuit on
a smoothed path avoids the orbiting and overshoot that come from aiming straight at the next waypoint.

*(practitioner)* **Lowe, T. (2004). Critically damped ease-in/ease-out smoothing. *Game Programming Gems 4*,
95–101.**
Closed-form critically damped spring smoothing: no overshoot and frame-rate independent. Unity's `SmoothDamp`
is based on it.
**Takeaway:** use it for every presentational angle (head look, body pitch, model blends) and for velocity
targets where overshoot reads as jitter.

---

## 6. Pathfinding in a voxel world

**Hart, P. E., Nilsson, N. J., & Raphael, B. (1968). A formal basis for the heuristic determination of minimum
cost paths. *IEEE Transactions on Systems Science and Cybernetics* 4(2), 100–107.**
A*. Listed as the baseline.

**Botea, A., Müller, M., & Schaeffer, J. (2004). Near optimal hierarchical path-finding. *Journal of Game
Development* 1(1), 7–28.**
HPA*: abstract the grid into clusters with entrances, plan at the abstract level, and refine lazily.
**Takeaway:** use it for long-range navigation without exploring thousands of nodes. Chunk sections (16³) make
natural clusters.

**Harabor, D., & Botea, A. (2008). Hierarchical path planning for multi-size agents in heterogeneous
environments. *IEEE Symposium on Computational Intelligence and Games (CIG 2008)*.**
[PDF](https://harabor.net/data/papers/harabor-botea-cig08.pdf)
Hierarchical Annotated A* (HAA*): annotate cells with *clearance* (largest agent that fits) per *capability*
(terrain type), so one graph serves every agent size and movement mode.
**Takeaway:** MobRewind hand-rolled "full-hitbox, fully submerged" checks per mob (the Bone Serpent's liquid
pathfinder, the Colossoteus water margin). Clearance per capability (walk, swim, fly, lava, climb) is the
general version.

**Harabor, D., & Grastien, A. (2011). Online graph pruning for pathfinding on grid maps. *AAAI 2011*.**
Jump Point Search: prune symmetric paths on uniform-cost grids, often an order of magnitude faster than A*.
A 3D variant also exists.
**Takeaway:** worth it for open water and air, which are large uniform volumes.

**Nash, A., Koenig, S., & Tovey, C. (2010). Lazy Theta\*: any-angle path planning and path length analysis in
3D. *AAAI 2010*.**
Any-angle paths with line-of-sight parent checks, done lazily so it's cheap in 3D grids.
**Takeaway:** it removes the staircase paths that make swimmers and flyers zig-zag. It's the principled form
of the Bone Serpent's "line-of-sight path shortcutting".

**Koenig, S., & Likhachev, M. (2002). D\* Lite. *AAAI 2002*.**
Incremental replanning that reuses previous search effort when the map or the start changes.
**Takeaway:** use it when a target keeps moving, or when blocks change near the path. It's an option; plain
replanning with time-slicing may be enough.

### 6.1 Long and turn-limited bodies

A grid search that knows only a mob's box plans paths its body can't follow: the Colossoteus (a 12-block rigid
front with a 6-block-wide jaw, turning about a point behind its head) is sent down channels and round bends it can't
turn in, then rocks or sticks. The same holds at small scale for anything longer than it is wide or unable to turn on
the spot: crocodiles, horses, centipedes, boats, big flyers. The literature's answer is to plan over the body's
*pose* (position and heading) with motions the body can make, and to check the whole body, not a box, along them.

**Lozano-Perez, T. (1983). Spatial planning: a configuration space approach. *IEEE Transactions on Computers*
32(2), 108-120.** [doi:10.1109/TC.1983.1676196](https://doi.org/10.1109/TC.1983.1676196)
Position and orientation together are one point in configuration space; blocked poses form configuration-space
obstacles, computed from the body's shape.
**Takeaway:** a long body's "where can it be" is a set of (x, z, heading) poses, which a `BodyShape` already lets us
test (`BodyClearance.fitsAt`). Precomputing the footprint per heading bin makes that test cheap enough for search.

**Reeds, J. A., & Shepp, L. A. (1990). Optimal paths for a car that goes both forwards and backwards. *Pacific
Journal of Mathematics* 145(2), 367-393.**
[Project Euclid](https://projecteuclid.org/journals/pacific-journal-of-mathematics/volume-145/issue-2/Optimal-paths-for-a-car-that-goes-both-forwards-and/pjm/1102645450.full)
With a minimum turning radius and reversing allowed, the shortest path between two poses is one of 48 families of
at most five arcs and straights, with cusps where it reverses. Dubins (section 5) is the forward-only case.
**Takeaway:** mobs that can back up (the Colossoteus swims astern) get Reeds-Shepp; those that can't get Dubins. Both
give closed-form pose-to-pose connections and the obstacle-free distance used as a heuristic.

**Dolgov, D., Thrun, S., Montemerlo, M., & Diebel, J. (2010). Path planning for autonomous vehicles in unknown
semi-structured environments. *International Journal of Robotics Research* 29(5), 485-501.**
[doi:10.1177/0278364909359210](https://dl.acm.org/doi/10.1177/0278364909359210) (conference version: *Practical search
techniques in path planning for autonomous driving*, AAAI workshop 2008,
[PDF](https://cdn.aaai.org/Workshops/2008/WS-08-10/WS08-10-006.pdf))
Hybrid A*: A* over grid cells that each keep one continuous pose (x, y, heading), expanded by short arcs at the
vehicle's turning limits; the heuristic is the larger of the obstacle-free Reeds-Shepp distance and a plain grid
distance around obstacles; every few expansions it tries a direct Reeds-Shepp shot to the goal; a *Voronoi field*
cost keeps the path near the middle of free space. Its edge over plain lattices shows most in tight manoeuvres.
**Takeaway:** the core planner for long bodies. It plans to a goal *pose*, so "arrive square to the ledge, facing the
prey" is a goal, not a separate lining-up behaviour; dead ends resolve into reversing manoeuvres or fail cleanly as
unreachable, which is the honest answer the Colossoteus lacked.

**Pivtoraiko, M., Knepper, R. A., & Kelly, A. (2009). Differentially constrained mobile robot motion planning in
state lattices. *Journal of Field Robotics* 26(3), 308-333.**
[doi:10.1002/rob.20285](https://onlinelibrary.wiley.com/doi/abs/10.1002/rob.20285)
Discretise poses into a regular lattice and precompute a small set of feasible motions (primitives) connecting each
pose to its reachable neighbours; then any graph search works.
**Takeaway:** the cheaper, fully discrete alternative to Hybrid A*. Primitives and their swept footprints can be
precomputed per body shape and turning radius once, which suits a voxel world and a tick budget.

**Laumond, J.-P., Sekhavat, S., & Vaisset, M. (1994). Collision-free motion planning for a nonholonomic mobile robot
with trailers. *4th IFAC Symposium on Robot Control*, 171-177.**
[ScienceDirect](https://www.sciencedirect.com/science/article/pii/S1474667017473113)
**Laumond, J.-P., Sekhavat, S., & Lamiraux, F. (1998). Guidelines in nonholonomic motion planning for mobile robots.
In *Robot Motion Planning and Control*, LNCIS 229.** [Springer](https://link.springer.com/chapter/10.1007/BFb0036070)
Plan first as if the body could move anywhere, then replace the path piece by piece with feasible (Reeds-Shepp)
connections, subdividing where they collide, then smooth. Works for robots towing trailers.
**Takeaway:** the incremental route for Behavioral: keep today's grid search for the corridor, then make its path
feasible for the body with the mob's turning radius, and call the goal unreachable where it can't be. Trailers are
our tails and segmented bodies; their joints follow the path (as `Tail` already does).

**Harabor & Botea (2008), section 6 above,** and **Wein, R., van den Berg, J. P., & Halperin, D. (2007). The
visibility-Voronoi complex and its applications. *Computational Geometry* 36, 66-87.**
[ScienceDirect](https://www.sciencedirect.com/science/article/pii/S0925772106000496)
**Choset, H., & Burdick, J. (2000). Sensor-based exploration: the hierarchical generalized Voronoi graph.
*International Journal of Robotics Research* 19(2), 96-125.**
[doi:10.1177/02783640022066770](https://journals.sagepub.com/doi/10.1177/02783640022066770)
Paths that keep a chosen clearance from walls where they can, between the shortest (visibility) path and the
safest (Voronoi, the middle of the free space) one.
**Takeaway:** a per-cell clearance field (distance to the nearest wall) gives both a cheap test (a channel narrower
than the body's turning room is out) and a cost that centres the path in rivers and corridors.

**Quinlan, S., & Khatib, O. (1993). Elastic bands: connecting path planning and control. *Proc. IEEE ICRA 1993*,
802-807.** [doi:10.1109/robot.1993.291936](https://doi.org/10.1109/robot.1993.291936)
A planned path deforms in real time to stay short, smooth and clear of obstacles as things move.
**Takeaway:** a cheap way to keep a long body's path smooth and centred between replans.

**Chitsaz, H., & LaValle, S. M. (2007). Time-optimal paths for a Dubins airplane. *Proc. 46th IEEE CDC*,
2379-2384.** [doi:10.1109/CDC.2007.4434966](https://doi.org/10.1109/CDC.2007.4434966)
Dubins curves with a climb-rate limit, for 3D.
**Takeaway:** the 3D extension for big swimmers and flyers whose pitch is limited.

*(practitioner)* **Pinter, M. (2001). Toward more realistic pathfinding. *Game Developer*, April 2001.**
[gamedeveloper.com](https://www.gamedeveloper.com/programming/toward-more-realistic-pathfinding)
"Directional A*": nodes carry an orientation, and each step checks the curve between parent and child against the
unit's size and turning radius; units turning more tightly when slow.
**Takeaway:** the game-industry version of the same idea, shipped in RTS games for vehicles.

**Domenici, P. (2001). The scaling of locomotor performance in predator-prey encounters: from fish to killer
whales. *Comparative Biochemistry and Physiology A* 131, 169-182.**
**Fish, F. E. (2002). Balancing requirements for stability and maneuverability in cetaceans. *Integrative and
Comparative Biology* 42(1), 85-93.** [doi:10.1093/icb/42.1.85](https://doi.org/10.1093/icb/42.1.85)
Across fish and cetaceans the turning radius grows with length (about 0.17 body lengths plus a constant; 5-20% of
body length is typical) while turning rate falls; flexible, slow animals turn tight, stiff fast ones trade radius
for rate.
**Takeaway:** realistic turning radii per mob from its size and build, rather than tuned by eye; a flexible
28-block monster turns within roughly 5 blocks, a stiff one needs much more.

*(practitioner)* **Brewer, D. (2017). 3D flight navigation using sparse voxel octrees. *Game AI Pro 3*, ch. 21.**
**Brewer, D., & Sturtevant, N. R. (2018). Benchmarks for pathfinding in 3D voxel space. *Proc. SoCS 2018*,
143-147.** [AAAI OJS](https://ojs.aaai.org/index.php/SOCS/article/view/18464)
The flying navigation system from Warframe, and a public benchmark of 3D voxel maps built from that game.
**Takeaway:** use it as the reference for flyers and swimmers. The benchmark lets us test our 3D planner
against published numbers.

---

## 7. Perception, world knowledge and level of detail

**Kallmann, M., & Thalmann, D. (1998). Modeling objects for interaction tasks. *Proc. Eurographics Workshop on
Computer Animation and Simulation '98*, 73–86.**
[Springer](https://link.springer.com/chapter/10.1007/978-3-7091-6375-7_6)
"Smart objects": objects describe how agents can interact with them (positions, gestures, preconditions), so
agent code stays generic. The Sims later made the idea famous.
**Takeaway:** a block/entity *affordance registry*: crops are edible, leaves are perchable, a turtle egg is
raidable, a boat is attackable. Mobs then query affordances and don't hard-code block lists. It also makes
mod compatibility (Et Futurum, BoP blocks) a data registration and not code.

**Sunshine-Hill, B. (2011). *Perceptually Driven Simulation*. PhD thesis, University of Pennsylvania.**
[ScholarlyCommons](https://repository.upenn.edu/edissertations/435/)
The "LOD Trader": choose each agent's simulation level of detail to maximise realism as the viewer
perceives it within a budget. Includes "alibi generation", which invents a plausible history when an
unobserved agent comes back into view.
**Takeaway:** mobs far from players or out of view can drop to cheaper thinking: lower selection rate, no
fine steering, coarse paths. This is the principled version of tick throttling.

---

## 8. Animal-behaviour models for mob archetypes

These turn "make it feel like a real animal" into equations. A mob port should be able to say "this is a
proportional-navigation pursuer" or "this prey uses flight initiation distance with a sector escape" and get
tested behaviour.

### Predators

**Brighton, C. H., Thomas, A. L. R., & Taylor, G. K. (2017). Terminal attack trajectories of peregrine falcons
are described by the proportional navigation guidance law of missiles. *PNAS* 114(51), 13495–13500.**
[doi:10.1073/pnas.1714532114](https://doi.org/10.1073/pnas.1714532114)
**Brighton, C. H., & Taylor, G. K. (2019). Hawks steer attacks using a guidance system tuned for close pursuit
of erratically manoeuvring targets. *Nature Communications* 10, 2462.**
[doi:10.1038/s41467-019-10454-z](https://doi.org/10.1038/s41467-019-10454-z)
Falcons intercept with proportional navigation (turn rate proportional to the line-of-sight rotation rate).
Hawks chasing erratic prey through clutter use a mixed law that adds a term turning them toward the prey's
current bearing (pursuit).
**Takeaway:** pursuit should be a parameterised guidance law, not "path to the target's current position every
N ticks". PN gives interceptions that lead the target (diving eagles, lunging sharks). The mixed law suits
close chases.

### Prey

**Ydenberg, R. C., & Dill, L. M. (1986). The economics of fleeing from predators. *Advances in the Study of
Behavior* 16, 229–249.**
**Lima, S. L., & Dill, L. M. (1990). Behavioral decisions made under the risk of predation: a review and
prospectus. *Canadian Journal of Zoology* 68(4), 619–640.**
**Cooper, W. E., & Blumstein, D. T. (eds.) (2015). *Escaping From Predators: An Integrative View of Escape
Decisions*. Cambridge University Press.**
Flight initiation distance (FID) is an economic decision. Prey flees when the cost of staying (risk) exceeds
the cost of fleeing (lost foraging, energy). FID grows with approach speed, directness and predator size, and
shrinks when there is cover or when the prey is invested in food or offspring.
**Takeaway:** "flee when the player is within 8 blocks" becomes a small, tunable model. A sprinting player
heading straight at a gazelle spooks it earlier than one walking past. A feeding mob tolerates more.

**Domenici, P., Blagburn, J. M., & Bacon, J. P. (2011). Animal escapology I: theoretical issues and emerging
trends in escape trajectories; II: escape trajectory case studies. *Journal of Experimental Biology*
214(15), 2463–2473 and 2474–2494.** [Part I (PMC)](https://pmc.ncbi.nlm.nih.gov/articles/PMC4495464/)
· [Part II](https://journals.biologists.com/jeb/article/214/15/2474/10418)
**Humphries, D. A., & Driver, P. M. (1970). Protean defence by prey animals. *Oecologia* 5, 285–302.**
Escape directions in most species aren't straight away from the threat. They're spread over a limited
sector, often multimodal, which keeps them unpredictable. "Protean" erratic zig-zags exist because
predictability is lethal.
**Takeaway:** sample escape headings from a per-species sector distribution. Zig-zag is an optional
primitive. This also avoids the classic vanilla flee bug of running into a wall straight behind.

### Groups

**Couzin, I. D., Krause, J., James, R., Ruxton, G. D., & Franks, N. R. (2002). Collective memory and spatial
sorting in animal groups. *Journal of Theoretical Biology* 218(1), 1–11.**
Zones of repulsion, orientation and attraction. Changing the zone widths switches a group between swarm,
torus (milling), dynamic parallel and highly parallel motion. Groups also show hysteresis between these
states ("collective memory").
**Takeaway:** a single herd/school primitive covers fish schools, herds and bird flocks by parameters, with
known regimes, so there's no per-mob tuning by trial and error.

### Wandering and time budgets

**Kareiva, P. M., & Shigesada, N. (1983). Analyzing insect movement as a correlated random walk. *Oecologia*
56, 234–238.**
Movement as steps with a persistent heading. The turning-angle distribution centres on zero.
**Takeaway:** wander should be a correlated random walk: keep a heading and perturb it. Vanilla's "pick a
random point within 10 blocks every N ticks" produces abrupt, aimless reversals.

**Langrock, R., King, R., Matthiopoulos, J., Thomas, L., Fortin, D., & Morales, J. M. (2012). Flexible and
practical modeling of animal telemetry data: hidden Markov models and extensions. *Ecology* 93(11),
2336–2342.** [doi:10.1890/11-2241.1](https://doi.org/10.1890/11-2241.1)
**Michelot, T., Langrock, R., & Patterson, T. A. (2016). moveHMM: an R package for the statistical modelling
of animal movement data using hidden Markov models. *Methods in Ecology and Evolution* 7(11), 1308–1315.**
Movement as a hidden Markov model over behavioural states (resting, foraging, travelling), each with its own
step-length and turning-angle distribution.
**Takeaway:** two uses.
(1) Generation: idle behaviour can be a small state-switching walk, so a mob alternates between grazing in
place and travelling.
(2) Validation: the same statistics (step length, turning angle, time per state) are an objective
behaviour-parity metric between an original modern mod and our port. See §10.

### Social insects

**Bonabeau, E., Theraulaz, G., & Deneubourg, J.-L. (1996). Quantitative study of the fixed threshold model for
the regulation of division of labour in insect societies. *Proc. R. Soc. B* 263, 1565–1569.**
**Theraulaz, G., & Bonabeau, E. (1999). A brief history of stigmergy. *Artificial Life* 5(2), 97–116.**
Response-threshold task allocation (an individual does a task when its stimulus exceeds the individual's
threshold) and stigmergy (coordination through marks left in the environment).
**Takeaway:** use this for colony mobs (leafcutter ants) instead of a central task scheduler. Pheromone trails
can be a world-level field that ants read and write.

---

## 9. Entity-Component-System (roadmap track)

**Bilas, S. (2002). A data-driven game object system. GDC 2002 (Dungeon Siege).** *(practitioner)*
[slides](https://www.gamedevs.org/uploads/data-driven-game-object-system.pdf)
Game objects built from data-defined components instead of a class hierarchy. The talk reports over 7,300
object types and 100,000+ placed objects. It's widely credited as the origin of component-based engines.
**Takeaway:** the motivating case: mob capabilities (swimmer, flyer, climber, breacher, herd member,
tameable) should compose, not inherit. MobRewind's 27 bespoke `*MoveHelper` classes are the inheritance
cost.

**Wiebusch, D., & Latoschik, M. E. (2015). Decoupling the entity-component-system pattern using semantic traits
for reusable realtime interactive systems. *IEEE 8th Workshop on Software Engineering and Architectures for
Realtime Interactive Systems (SEARIS)*.**
Semantic traits describe what an entity *is* or *can do*, independent of its class, so systems written once
are reused across entities.
**Takeaway:** in 1.7.10 we can't change the `Entity` hierarchy, but we can attach traits and capabilities as
data, even to vanilla and other mods' entities, through `IExtendedEntityProperties`.

**Raffaillac, T., & Huot, S. (2019). Polyphony: programming interfaces and interactions with the
entity-component-system model. *Proc. ACM Hum.-Comput. Interact.* 3(EICS), Article 8.** (EICS 2019 best paper)
ECS applied outside games. Systems select entities by the components they have, and run continuously in a
defined order.
**Takeaway:** a readable account of what ECS gives you beyond performance: behaviour by component
presence, and an explicit system order.

**Redmond, P., et al. (2025).** See §4. The formal model and the determinism result for disjoint writes.

**Tasnim, A., & Zhao, T. (2026). The essence of entity component system. *Proc. ACM SAC '26*, 1320–1329.**
[arXiv:2606.14919](https://arxiv.org/abs/2606.14919)
Formalises archetype ECS as compositional state transitions and compares it with object-oriented designs in a
tower-defence benchmark. Archetype ECS gives higher and more stable frame rates.

**Cox et al. (2025). Run-time performance comparison of sparse-set and archetype entity-component systems.
*Computer Graphics & Visual Computing (CGVC) 2025*, Eurographics.**
[EG Digital Library](https://diglib.eg.org/items/6e291ae6-e32c-4c21-a89b-021fd9986ede)
Sparse sets make adding and removing components cheap but iterate slower at scale. Archetypes iterate up to
about 2× faster at high entity counts but pay on composition changes.
**Takeaway (both performance papers):** a Minecraft server ticks hundreds, not hundreds of thousands, of AI
mobs, and the JVM, chunk access and pathfinding dominate the cost. The reason to adopt ECS here is
architectural (composition, explicit write sets, determinism), not cache efficiency. Choose the storage that
makes component changes cheap (sparse-set-like), because mobs change capabilities (tamed, ridden, grown up)
more often than we need bulk iteration.

**Casals, A., & Brandão, A. A. F. (2025). HECATE: an ECS-based framework for teaching and developing
multi-agent systems. *ECAI 2025*.** [arXiv:2509.06431](https://arxiv.org/abs/2509.06431)
Applies ECS to multi-agent systems, treating agent concepts as components and systems.
**Takeaway:** prior art for "agents as ECS". Read it before designing our ECS phase.

**Härkönen, T. (2019). *Advantages and Implementation of Entity-Component-Systems*. Bachelor's thesis, Tampere
University.** [PDF](https://trepo.tuni.fi/bitstream/handle/123456789/27593/H%C3%A4rk%C3%B6nen.pdf)
A short, readable survey of ECS design choices (storage, queries, system scheduling). A good first read.

---

## 10. Networking, presentation, multipart bodies and validation

**Bernier, Y. W. (2001). Latency compensating methods in client/server in-game protocol design and
optimization. *Game Developers Conference 2001*.** *(practitioner)*
The standard description of client interpolation of server snapshots and prediction.
**Takeaway:** the client must own only *presentation*: interpolated transforms and animation derived from
synced intent. MobRewind's animation contract (one owner for client position, animation upkeep on
tracker-only paths) is a special case.

**Aristidou, A., & Lasenby, J. (2011). FABRIK: a fast, iterative solver for the inverse kinematics problem.
*Graphical Models* 73(5), 243–260.**
Iterative forward and backward reaching along a chain of fixed-length segments.
**Takeaway:** a general follow-the-leader solver for segmented bodies (Bone Serpent, Void Worm, Cave
Centipede, Colossoteus rig). It can replace per-mob trail code, with constraints for terrain collision.

**McKeeman, W. M. (1998). Differential testing for software. *Digital Technical Journal* 10(1), 100–107.**
Run two implementations of the same specification on the same inputs and investigate any difference.
**Takeaway:** together with the movement statistics in §8, this gives a parity method. Record traces from
the original mod (modern Minecraft) and from our port in the same scenario, and compare distributions:
step length, turn angle, time per activity, attack intervals. "Feels off" becomes a number.
