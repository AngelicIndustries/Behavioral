#!/usr/bin/env python3
"""Turns a modern mob's registerGoals into a Behavioral brain, as a first draft of a port.

Reads decompiled 1.20.1 entity sources (official names), finds each mob's registerGoals, and writes the matching
ModernGoals selectors: shared goals map to their Behavioral classes with the same arguments, the mob's own goals
become TODO lines, and anything the tool can't translate is marked TODO with the original text.

With the trace recorder's catalogue it also writes the body: size, attributes, motor and navigation profile.

Usage: port_goals.py <Entity.java or a directory of them> [out dir] [catalogue.jsonl]
       (prints to stdout without an out dir)
"""
import json
import os
import re
import sys

# Original class -> Behavioral class, for goals whose arguments carry over as they are after the mob.
SAME = {
    'FloatGoal', 'PanicGoal', 'RandomStrollGoal', 'RandomSwimmingGoal', 'MeleeAttackGoal', 'BreedGoal',
    'FollowParentGoal', 'TemptGoal', 'AvoidEntityGoal', 'TryFindWaterGoal', 'BreathAirGoal', 'FollowBoatGoal',
    'SitWhenOrderedToGoal', 'FollowOwnerGoal', 'EntityAINearestTarget3D', 'AnimalAIWanderRanged', 'AnimalAIHerdPanic',
    'AnimalAIPanicBaby', 'AnimalAIRideParent', 'CreatureAITargetItems', 'AnimalAIFindWater', 'AnimalAILeaveWater',
    'AnimalAISwimBottom', 'AnimalAIRandomSwimming', 'SemiAquaticAIRandomSwimming', 'BottomFeederAIWander',
    'TameableAITempt', 'TameableAIFollowOwner', 'TameableAIFollowOwnerWater', 'FlyingAIFollowOwner',
    'AnimalAIFleeLight', 'AnimalAILeapRandomly',
}
RENAMED = {
    'LookAtPlayerGoal': 'LookGoals.LookAtPlayer',
    'RandomLookAroundGoal': 'LookGoals.RandomLookAround',
    'NearestAttackableTargetGoal': 'TargetGoals.NearestAttackable',
    'OwnerHurtByTargetGoal': 'TargetGoals.OwnerHurtBy',
    'OwnerHurtTargetGoal': 'TargetGoals.OwnerHurt',
    'ResetUniversalAngerTargetGoal': 'TargetGoals.ResetUniversalAnger',
    'NonTameRandomTargetGoal': 'TargetGoals.NonTameRandom',
    'WaterAvoidingRandomStrollGoal': 'RandomStrollGoal',
}
# The mobs' own goals that a shared Behavioral goal covers in the common case.
HINTS = {
    'AIFlyIdle': 'AIFlyIdle', 'AIWanderIdle': 'AIFlyIdle', 'LayEggGoal': 'LayEggGoal', 'MateGoal': 'MateGoal',
    'AIMelee': 'AnimatedMeleeGoal', 'AttackGoal': 'AnimatedMeleeGoal', 'AIAttack': 'AnimatedMeleeGoal',
}
# Modern bases whose registerGoals adds nothing.
VANILLA_BASES = {
    'Mob', 'PathfinderMob', 'AgeableMob', 'Animal', 'TamableAnimal', 'Monster', 'WaterAnimal', 'AbstractFish',
    'AbstractSchoolingFish', 'FlyingMob', 'AmbientCreature', 'ShoulderRidingEntity', 'AbstractGolem',
}
ALERTING = {'HurtByTargetGoal': 'TargetGoals.HurtBy', 'AnimalAIHurtByTargetNotBaby': 'AnimalAIHurtByTargetNotBaby'}


def block(text, start):
    """The text between the brace at or after start and its match."""
    i = text.index('{', start)
    depth = 0
    for j in range(i, len(text)):
        if text[j] == '{':
            depth += 1
        elif text[j] == '}':
            depth -= 1
            if depth == 0:
                return text[i + 1:j]
    raise ValueError('unbalanced braces')


def split_args(text):
    args, depth, cur = [], 0, ''
    for ch in text:
        if ch in '([{':
            depth += 1
        elif ch in ')]}':
            depth -= 1
        if ch == ',' and depth == 0:
            args.append(cur.strip())
            cur = ''
        else:
            cur += ch
    if cur.strip():
        args.append(cur.strip())
    return args


def statements(body):
    """Each addGoal call: (selector, priority, goal expression)."""
    for m in re.finditer(r'this\.(goalSelector|targetSelector)\.addGoal\(', body):
        i = m.end()
        depth = 1
        j = i
        while depth:
            if body[j] == '(':
                depth += 1
            elif body[j] == ')':
                depth -= 1
            j += 1
        args = split_args(body[i:j - 1])
        yield m.group(1), args[0], args[1]


# Modern vanilla classes and their 1.7.10 counterparts; modern-only mobs are marked.
CLASSES = {
    'Player': 'EntityPlayer', 'LivingEntity': 'EntityLivingBase', 'Mob': 'EntityLiving', 'Monster': 'EntityMob',
    'PathfinderMob': 'EntityCreature', 'Animal': 'EntityAnimal', 'TamableAnimal': 'EntityTameable',
    'WaterAnimal': 'EntityWaterMob', 'Villager': 'EntityVillager', 'AbstractVillager': 'EntityVillager',
    'Chicken': 'EntityChicken', 'Cow': 'EntityCow', 'Pig': 'EntityPig', 'Sheep': 'EntitySheep', 'Wolf': 'EntityWolf',
    'Cat': 'EntityOcelot', 'Ocelot': 'EntityOcelot', 'AbstractHorse': 'EntityHorse', 'Horse': 'EntityHorse',
    'Squid': 'EntitySquid', 'Bat': 'EntityBat', 'IronGolem': 'EntityIronGolem', 'Creeper': 'EntityCreeper',
    'Zombie': 'EntityZombie', 'AbstractSkeleton': 'EntitySkeleton', 'Skeleton': 'EntitySkeleton',
    'Spider': 'EntitySpider', 'Slime': 'EntitySlime', 'Silverfish': 'EntitySilverfish', 'EnderMan': 'EntityEnderman',
    'Witch': 'EntityWitch', 'Blaze': 'EntityBlaze', 'Ghast': 'EntityGhast', 'ZombifiedPiglin': 'EntityPigZombie',
}
MODERN_ONLY = {
    'Fox', 'Rabbit', 'Turtle', 'Bee', 'Dolphin', 'AbstractFish', 'Cod', 'Salmon', 'TropicalFish', 'Pufferfish',
    'Frog', 'Axolotl', 'Goat', 'Panda', 'PolarBear', 'Llama', 'Parrot', 'Fox', 'Drowned', 'Phantom', 'Piglin',
    'Hoglin', 'Strider', 'Guardian', 'Shulker', 'Endermite',
}


def classes(text):
    def swap(m):
        name = m.group(1)
        if name in CLASSES:
            return CLASSES[name] + '.class'
        if name in MODERN_ONLY:
            return name + '.class /* TODO no 1.7.10 counterpart */'
        return m.group(0)
    return re.sub(r'\b([A-Z]\w*)\.class\b', swap, text)


def arg(text):
    text = classes(text.strip())
    if re.fullmatch(r'(\(Predicate\)\s*)?null', text):
        return 'x -> true'
    m = re.match(r'Ingredient\.of\((.*)\)$', text, re.S)
    if m:
        return 'TemptGoal.anyOf(/* TODO items for %s */)' % ' '.join(m.group(1).split()).replace('*/', '')
    if text.startswith('Ingredient.'):
        tags = re.findall(r'AMTagRegistry\.(\w+)', text)
        return 'TemptGoal.anyOf(/* TODO items for %s */)' % (', '.join(tags) or 'an ingredient')
    if text.startswith('new Class[]{') or text.startswith('new Class[0]'):
        inner = text[text.find('{') + 1:text.rfind('}')] if '{' in text else ''
        return inner
    if '->' in text or '::' in text:
        return text + ' /* TODO check */'
    return text


def translate(expr, own, entity=''):
    """The Behavioral factory for one goal expression, or a TODO line."""
    expr = ' '.join(expr.split())
    alert = '.setAlertOthers(' in expr
    expr = re.sub(r'^\((new .*)\)\.setAlertOthers\(.*\)$', r'\1', expr)
    anonymous = None
    gate = None
    m = re.match(r'new ([A-Za-z0-9_$.]+)\((.*?)\)\s*\{(.*)\}$', expr)
    if m:
        anonymous = sorted(set(re.findall(r'(?:public|protected) [\w<>]+ (\w+)\(', m.group(3))))
        name, raw = m.group(1), m.group(2)
        if anonymous in (['canUse'], ['canContinueToUse', 'canUse']):
            use = condition(method(m.group(3), 'canUse') or '', entity)
            keep = method(m.group(3), 'canContinueToUse')
            if use and (keep is None or condition(keep.replace('canContinueToUse', 'canUse'), entity) == use):
                gate = ('onlyWhen' if keep is None else 'onlyWhile', use)
                anonymous = None
    else:
        m = re.match(r'new ([A-Za-z0-9_$.]+)\((.*)\)$', expr)
        if not m:
            return None, 'TODO: ' + expr
        name, raw = m.group(1), m.group(2)
    short = name.split('.')[-1].split('$')[-1]
    args = split_args(raw)
    takes_mob = args and args[0] == 'this'
    rest = [arg(a) for a in args[1:]] if takes_mob else [arg(a) for a in args]
    note = ''
    if anonymous is not None:
        note = ' // TODO anonymous subclass overrides %s' % ', '.join(anonymous)
    def gated(goal):
        if gate is None:
            return 'p -> ' + goal
        return 'p -> ModernGoals.%s(%s, %s) /* TODO check the condition */' % (gate[0], gate[1], goal)

    if short in ALERTING and takes_mob:
        cls = ALERTING[short]
        classes = [r for r in rest if r]
        return short, gated('new %s<>(%s)' % (cls, ', '.join(['p', 'NAV', 'true' if alert else 'false'] + classes))) + note
    if short in SAME or short in RENAMED:
        cls = RENAMED.get(short, short)
        if not takes_mob:
            return short, 'TODO: %s' % expr
        if short in ('NearestAttackableTargetGoal', 'EntityAINearestTarget3D') and len(rest) == 3:
            # (class, mustSee, mustReach) -> (class, 10, mustSee, mustReach, any)
            rest = [rest[0], '10', rest[1], rest[2], 'x -> true']
        return short, gated('new %s<>(%s)' % (cls, ', '.join(['p', 'NAV'] + rest))) + note
    if short in own or not takes_mob:
        hint = ' -> start from %s' % HINTS[short] if short in HINTS else ''
        return None, 'TODO own goal %s(%s)%s' % (short, ', '.join(rest), hint)
    return None, 'TODO unknown goal %s(%s)' % (short, ', '.join(rest))


# Move controls and navigators -> motor and navigation profile.
MOTORS = {
    'AquaticMoveController': '.motor(SteerMotor.of(SteerMotor.Profile.SWIMMER))',
    'FlightMoveController': '.motor(SteerMotor.of(SteerMotor.Profile.FLYER))',
    'FlyingMoveControl': '.motor(SteerMotor.of(SteerMotor.Profile.FLYER))',
    'AnimalSwimMoveControllerSink': '.motor(SwitchMotor.amphibious(SteerMotor.Profile.SWIMMER))',
}
NAVS = {
    'GroundPathNavigation': 'NavProfile.MODERN_WALKER',
    'GroundPathNavigatorWide': 'NavProfile.MODERN_WALKER',
    'AdvancedPathNavigateNoTeleport': 'NavProfile.MODERN_WALKER',
    'WaterBoundPathNavigation': 'NavProfile.of(Free.swimmer())',
    'SwimmerJumpPathNavigator': 'NavProfile.of(Free.swimmer())',
    'SemiAquaticPathNavigator': 'NavProfile.of(Either.of(Ground.walker(), Free.swimmer()))',
    'FlyingPathNavigation': 'NavProfile.of(Free.flyer())',
    'DirectPathNavigator': 'NavProfile.of(Free.flyer())',
    'WallClimberNavigation': 'NavProfile.of(Ground.walker().climbing(true, true))',
    'SmartClimbPathNavigator': 'NavProfile.of(Ground.walker().climbing(true, true))',
}


def body_lines(entry):
    """The body's lines from its catalogue entry."""
    attributes = entry.get('attributes', {})
    move = entry.get('moveControl', '').split('.')[-1]
    nav = entry.get('navigation', '').split('.')[-1]
    lines = ['// Body, from the 1.20.1 catalogue: setSize(%sF, %sF)' % (entry.get('width'), entry.get('height'))]
    for name, attribute in (('maxHealth', 'generic.max_health'), ('movementSpeed', 'generic.movement_speed'),
                            ('followRange', 'generic.follow_range'), ('attackDamage', 'generic.attack_damage'),
                            ('knockbackResistance', 'generic.knockback_resistance')):
        if attribute in attributes:
            lines.append('//   %s %s' % (name, attributes[attribute]))
    profile = NAVS.get(nav, 'NavProfile.MODERN_WALKER /* TODO navigation %s */' % nav)
    lines.append('static final NavProfile NAV = %s;' % profile)
    motor = MOTORS.get(move, '' if move == 'MoveControl' else '/* TODO move control %s */' % move)
    return lines, motor


# Modern calls on a mob and their 1.7.10 counterparts, for translated conditions.
CALLS = [
    (r'\.isBaby\(\)', '.isChild()'), (r'\.isTame\(\)', '.isTamed()'), (r'\.getTarget\(\)', '.getAttackTarget()'),
    (r'\.isInWaterOrBubble\(\)', '.isInWater()'), (r'\.getAirSupply\(\)', '.getAir()'),
    (r'\.isAlive\(\)', '.isEntityAlive()'), (r'\.isVehicle\(\)', '.riddenByEntity != null'),
    (r'\.isPassenger\(\)', '.ridingEntity != null'), (r'\.onGround\(\)', '.onGround'),
    (r'\.getRandom\(\)', '.getRNG()'), (r'\.getMainHandItem\(\)\.isEmpty\(\)', '.getHeldItem() == null'),
    (r'\.level\(\)\.getDifficulty\(\)', '.worldObj.difficultySetting'), (r'\.level\(\)', '.worldObj'),
    (r'\bDifficulty\.PEACEFUL\b', 'EnumDifficulty.PEACEFUL'),
    (r'\.getX\(\)', '.posX'), (r'\.getY\(\)', '.posY'), (r'\.getZ\(\)', '.posZ'),
]


def condition(body, entity):
    """The extra condition of an anonymous canUse that adds one to super.canUse(), as a lambda on the mob, or None."""
    m = re.fullmatch(r'return (.+) && super\.canUse\(\);', body) or re.fullmatch(r'return super\.canUse\(\) && (.+);', body)
    if not m or 'super.' in m.group(1) or 'this.mob' in m.group(1):
        return None
    cond = m.group(1).replace(entity + '.this.', 'mob.')
    if re.search(r'\bthis\.', cond):
        return None
    for pattern, replacement in CALLS:
        cond = re.sub(pattern, replacement, cond)
    return 'mob -> ' + cond


def method(body_text, name):
    m = re.search(r'public boolean %s\(\) \{\s*(.*?)\s*\}(?=\s*(public|protected|$))' % name, body_text, re.S)
    return ' '.join(m.group(1).split()) if m else None


def own_goals(text):
    return set(re.findall(r'class (\w+) extends \w+', text))


def port(path, catalogue=None):
    text = open(path, encoding='utf-8').read()
    m = re.search(r'void registerGoals\(\)', text)
    if not m:
        return None
    entity = os.path.basename(path)[:-5]
    own = own_goals(text)
    body = block(text, m.end())
    lines = {'goalSelector': [], 'targetSelector': []}
    todos = 0
    names = {}
    for selector, priority, expr in statements(body):
        short, factory = translate(expr, own, entity)
        if 'TODO' in factory and not factory.startswith('TODO'):
            todos += 1
        if factory.startswith('TODO'):
            todos += 1
            lines[selector].append('                // %s, priority %s' % (factory, priority))
            continue
        base = short[0].lower() + short[1:]
        base = re.sub(r'Goal$', '', base) or base
        names[base] = names.get(base, 0) + 1
        name = base if names[base] == 1 else '%s%d' % (base, names[base])
        lines[selector].append('                .add(%s, "%s", %s)' % (priority, name, factory))
    parent = re.search(r'class %s extends (\w+)' % entity, text)
    if 'super.registerGoals()' in body and parent and parent.group(1) not in VANILLA_BASES:
        lines['goalSelector'].insert(0, '                // TODO %s.registerGoals() adds more' % parent.group(1))
        todos += 1
    head, motor = [], ''
    entry = (catalogue or {}).get(entity)
    if entry:
        head, motor = body_lines(entry)
        todos += 'TODO' in '\n'.join(head) + motor
    out = ['// %s: generated by tools/port_goals.py, %d TODO.' % (entity, todos)] + head + [
           'public static final Behavior<%s> BEHAVIOR = Behavior.builder(' % entity,
           '        Nodes.parallel(',
           '            "ai",',
           '            ModernGoals.<%s>targetSelector()' % entity]
    out += lines['targetSelector']
    out += ['                .build(),', '            ModernGoals.<%s>goalSelector()' % entity]
    out += lines['goalSelector']
    out += ['                .build(),', '            ModernGoals.controls()))', '    .walk(WalkProfile.NATURAL)']
    if motor:
        out.append('    ' + motor)
    out.append('    .build();')
    return entity, todos, '\n'.join(out) + '\n'


def main(source, out_dir=None, catalogue_file=None):
    catalogue = {}
    if catalogue_file:
        for line in open(catalogue_file, encoding='utf-8'):
            entry = json.loads(line)
            catalogue[entry.get('class', '').split('.')[-1]] = entry
    paths = [source] if source.endswith('.java') else sorted(
        os.path.join(source, f) for f in os.listdir(source) if f.endswith('.java'))
    total = mobs = clean = 0
    for path in paths:
        result = port(path, catalogue)
        if result is None:
            continue
        entity, todos, java = result
        mobs += 1
        total += todos
        clean += todos == 0
        if out_dir:
            os.makedirs(out_dir, exist_ok=True)
            open(os.path.join(out_dir, entity + '.java.txt'), 'w').write(java)
        else:
            print(java)
    print('%d mobs, %d with nothing left to do, %d TODO lines' % (mobs, clean, total), file=sys.stderr)


if __name__ == '__main__':
    main(*sys.argv[1:])
