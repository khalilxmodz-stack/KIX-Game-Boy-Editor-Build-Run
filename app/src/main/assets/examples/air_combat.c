/*
 * KIX SKY RAID - Air Combat for Nintendo Game Boy DMG
 * Made by KHALILXMODZ.
 *
 * Controls:
 *   D-pad : Fly
 *   A     : Fire
 *   B     : Smart bomb (3 per flight)
 *   START : Start / pause / resume
 *
 * This is a complete single-file game example for the bundled legacy
 * GBDK Emscripten 1.0.2 GBZ80 compiler.
 */
#include <gb/gb.h>
#include <gb/console.h>
#include <stdio.h>

#define PLAYER_SPRITE 0
#define ENEMY_FIRST 1
#define ENEMY_COUNT 4
#define BULLET_FIRST 5
#define BULLET_COUNT 4
#define FOE_BULLET_FIRST 9
#define FOE_BULLET_COUNT 3

#define GAME_TITLE 0
#define GAME_PLAYING 1
#define GAME_PAUSED 2
#define GAME_OVER 3

#define ENEMY_OFF 0
#define ENEMY_ALIVE 1
#define ENEMY_EXPLODING 2

#define TILE_PLAYER 0
#define TILE_ENEMY 1
#define TILE_PLAYER_BULLET 2
#define TILE_ENEMY_BULLET 3
#define TILE_EXPLOSION_A 4
#define TILE_EXPLOSION_B 5
#define TILE_EMPTY 6

#define PLAYER_MIN_X 8
#define PLAYER_MAX_X 144
#define PLAYER_MIN_Y 42
#define PLAYER_MAX_Y 128

#define REG_NR21 (*(volatile UINT8 *)0xFF16)
#define REG_NR22 (*(volatile UINT8 *)0xFF17)
#define REG_NR23 (*(volatile UINT8 *)0xFF18)
#define REG_NR24 (*(volatile UINT8 *)0xFF19)
#define REG_NR41 (*(volatile UINT8 *)0xFF20)
#define REG_NR42 (*(volatile UINT8 *)0xFF21)
#define REG_NR43 (*(volatile UINT8 *)0xFF22)
#define REG_NR44 (*(volatile UINT8 *)0xFF23)
#define REG_NR50 (*(volatile UINT8 *)0xFF24)
#define REG_NR51 (*(volatile UINT8 *)0xFF25)
#define REG_NR52 (*(volatile UINT8 *)0xFF26)

/* Each 8x8 Game Boy tile uses two bytes per pixel row. */
const unsigned char aircraft_tiles[] = {
    /* 0: player fighter, nose pointing upward */
    0x18,0x18, 0x3C,0x3C, 0x7E,0x7E, 0xDB,0x99,
    0xFF,0x81, 0x3C,0x3C, 0x3C,0x24, 0x18,0x18,

    /* 1: enemy fighter, nose pointing downward */
    0x18,0x18, 0x3C,0x24, 0x3C,0x3C, 0xFF,0x81,
    0xDB,0x99, 0x7E,0x7E, 0x3C,0x3C, 0x18,0x18,

    /* 2: player laser */
    0x18,0x18, 0x18,0x18, 0x3C,0x3C, 0x3C,0x3C,
    0x3C,0x3C, 0x18,0x18, 0x18,0x18, 0x00,0x00,

    /* 3: enemy projectile */
    0x00,0x00, 0x18,0x18, 0x3C,0x24, 0x7E,0x42,
    0x7E,0x42, 0x3C,0x24, 0x18,0x18, 0x00,0x00,

    /* 4: explosion frame A */
    0x18,0x18, 0x5A,0x42, 0x3C,0x24, 0xE7,0x81,
    0xE7,0x81, 0x3C,0x24, 0x5A,0x42, 0x18,0x18,

    /* 5: explosion frame B */
    0x42,0x00, 0x24,0x18, 0x99,0x81, 0x3C,0x18,
    0x3C,0x18, 0x99,0x81, 0x24,0x18, 0x42,0x00,

    /* 6: transparent/hidden sprite tile */
    0x00,0x00, 0x00,0x00, 0x00,0x00, 0x00,0x00,
    0x00,0x00, 0x00,0x00, 0x00,0x00, 0x00,0x00
};

typedef struct
{
    UINT8 x;
    UINT8 y;
    UINT8 state;
    UINT8 fire_timer;
    UINT8 explosion_timer;
} Enemy;

typedef struct
{
    UINT8 x;
    UINT8 y;
    UINT8 active;
} Projectile;

static Enemy enemies[ENEMY_COUNT];
static Projectile player_bullets[BULLET_COUNT];
static Projectile enemy_bullets[FOE_BULLET_COUNT];

static UINT8 player_x = 76;
static UINT8 player_y = 126;
static UINT8 player_lives = 3;
static UINT8 smart_bombs = 3;
static UINT8 player_invulnerable = 0;
static UINT8 fire_cooldown = 0;
static UINT8 spawn_timer = 45;
static UINT8 wave_number = 1;
static UINT8 wave_kills = 0;
static UINT8 banner_timer = 0;
static UINT8 hud_timer = 0;
static UINT8 game_state = GAME_TITLE;
static UINT8 previous_keys = 0;
static UINT8 random_seed = 0x5D;
static UINT16 frame_number = 0;
static UINT16 score = 0;

static void hide_sprite(UINT8 sprite_number)
{
    set_sprite_tile(sprite_number, TILE_EMPTY);
    move_sprite(sprite_number, 0, 0);
}

static void hide_all_sprites(void)
{
    UINT8 i;
    for (i = 0; i < 12; i++)
    {
        hide_sprite(i);
    }
}

static void clear_text_rows(UINT8 first_row, UINT8 last_row)
{
    UINT8 row;
    for (row = first_row; row < last_row; row++)
    {
        gotoxy(0, row);
        printf("                    ");
    }
}

static UINT8 random_byte(void)
{
    random_seed = (UINT8)(random_seed * 17U + (UINT8)frame_number + 13U);
    return random_seed;
}

static void sound_init(void)
{
    REG_NR52 = 0x80;
    REG_NR50 = 0x77;
    REG_NR51 = 0xFF;
}

static void sound_fire(void)
{
    REG_NR21 = 0x80;
    REG_NR22 = 0xA3;
    REG_NR23 = 0x70;
    REG_NR24 = 0x87;
}

static void sound_explosion(void)
{
    REG_NR41 = 0x18;
    REG_NR42 = 0xF2;
    REG_NR43 = 0x35;
    REG_NR44 = 0x80;
}

static void show_hud(void)
{
    gotoxy(0, 0);
    printf("S:%u L:%u W:%u B:%u",
           (unsigned int)score,
           (unsigned int)player_lives,
           (unsigned int)wave_number,
           (unsigned int)smart_bombs);
    gotoxy(0, 1);
    printf("A:FIRE  B:BOMB  START");
}

static void show_title(void)
{
    clear_text_rows(0, 18);
    gotoxy(3, 2);
    printf("KIX SKY RAID");
    gotoxy(4, 5);
    printf("AIR COMBAT");
    gotoxy(1, 8);
    printf("D-PAD: FLY YOUR JET");
    gotoxy(1, 10);
    printf("A: FIRE  B: SMART BOMB");
    gotoxy(2, 13);
    printf("START TO LAUNCH");
    gotoxy(3, 16);
    printf("BY KHALILXMODZ");
    set_sprite_tile(PLAYER_SPRITE, TILE_PLAYER);
    move_sprite(PLAYER_SPRITE, 84, 112);
    SHOW_SPRITES;
}

static void show_game_over(void)
{
    hide_all_sprites();
    HIDE_SPRITES;
    clear_text_rows(0, 18);
    gotoxy(5, 4);
    printf("MISSION OVER");
    gotoxy(4, 7);
    printf("FINAL SCORE");
    gotoxy(7, 9);
    printf("%u", (unsigned int)score);
    gotoxy(3, 13);
    printf("START TO FLY AGAIN");
    gotoxy(3, 16);
    printf("KIX SKY RAID");
    game_state = GAME_OVER;
}

static void clear_projectiles(void)
{
    UINT8 i;
    for (i = 0; i < BULLET_COUNT; i++)
    {
        player_bullets[i].active = 0;
        hide_sprite((UINT8)(BULLET_FIRST + i));
    }
    for (i = 0; i < FOE_BULLET_COUNT; i++)
    {
        enemy_bullets[i].active = 0;
        hide_sprite((UINT8)(FOE_BULLET_FIRST + i));
    }
}

static void reset_enemies(void)
{
    UINT8 i;
    for (i = 0; i < ENEMY_COUNT; i++)
    {
        enemies[i].x = 0;
        enemies[i].y = 0;
        enemies[i].state = ENEMY_OFF;
        enemies[i].fire_timer = 0;
        enemies[i].explosion_timer = 0;
        hide_sprite((UINT8)(ENEMY_FIRST + i));
    }
}

static void start_game(void)
{
    player_x = 76;
    player_y = 126;
    player_lives = 3;
    smart_bombs = 3;
    player_invulnerable = 0;
    fire_cooldown = 0;
    spawn_timer = 35;
    wave_number = 1;
    wave_kills = 0;
    banner_timer = 0;
    hud_timer = 0;
    score = 0;
    frame_number = 0;
    random_seed = 0x5D;
    reset_enemies();
    clear_projectiles();
    clear_text_rows(0, 18);
    set_sprite_tile(PLAYER_SPRITE, TILE_PLAYER);
    set_sprite_prop(PLAYER_SPRITE, 0);
    move_sprite(PLAYER_SPRITE, (UINT8)(player_x + 8), (UINT8)(player_y + 16));
    SHOW_SPRITES;
    sound_init();
    game_state = GAME_PLAYING;
    show_hud();
}

static UINT8 rectangles_touch(UINT8 ax, UINT8 ay, UINT8 bx, UINT8 by)
{
    if ((UINT16)ax + 7U < bx) return 0;
    if ((UINT16)bx + 7U < ax) return 0;
    if ((UINT16)ay + 7U < by) return 0;
    if ((UINT16)by + 7U < ay) return 0;
    return 1;
}

static void damage_player(void)
{
    if (player_invulnerable != 0) return;
    if (player_lives != 0) player_lives--;
    player_invulnerable = 70;
    sound_explosion();
    if (player_lives == 0)
    {
        show_game_over();
        return;
    }
    player_x = 76;
    player_y = 126;
    move_sprite(PLAYER_SPRITE, (UINT8)(player_x + 8), (UINT8)(player_y + 16));
}

static void spawn_enemy(void)
{
    UINT8 i;
    UINT8 x;
    for (i = 0; i < ENEMY_COUNT; i++)
    {
        if (enemies[i].state == ENEMY_OFF)
        {
            x = (UINT8)(12U + (random_byte() % 133U));
            enemies[i].x = x;
            enemies[i].y = 28;
            enemies[i].state = ENEMY_ALIVE;
            enemies[i].fire_timer = (UINT8)(55U + (random_byte() % 35U));
            enemies[i].explosion_timer = 0;
            set_sprite_tile((UINT8)(ENEMY_FIRST + i), TILE_ENEMY);
            move_sprite((UINT8)(ENEMY_FIRST + i), (UINT8)(x + 8), 44);
            return;
        }
    }
}

static void fire_player_weapon(void)
{
    UINT8 i;
    for (i = 0; i < BULLET_COUNT; i++)
    {
        if (!player_bullets[i].active)
        {
            player_bullets[i].active = 1;
            player_bullets[i].x = (UINT8)(player_x + 3);
            player_bullets[i].y = (UINT8)(player_y - 5);
            set_sprite_tile((UINT8)(BULLET_FIRST + i), TILE_PLAYER_BULLET);
            move_sprite((UINT8)(BULLET_FIRST + i),
                        (UINT8)(player_bullets[i].x + 8),
                        (UINT8)(player_bullets[i].y + 16));
            sound_fire();
            return;
        }
    }
}

static void fire_enemy_weapon(UINT8 enemy_index)
{
    UINT8 i;
    for (i = 0; i < FOE_BULLET_COUNT; i++)
    {
        if (!enemy_bullets[i].active)
        {
            enemy_bullets[i].active = 1;
            enemy_bullets[i].x = (UINT8)(enemies[enemy_index].x + 3);
            enemy_bullets[i].y = (UINT8)(enemies[enemy_index].y + 7);
            set_sprite_tile((UINT8)(FOE_BULLET_FIRST + i), TILE_ENEMY_BULLET);
            move_sprite((UINT8)(FOE_BULLET_FIRST + i),
                        (UINT8)(enemy_bullets[i].x + 8),
                        (UINT8)(enemy_bullets[i].y + 16));
            return;
        }
    }
}

static void explode_enemy(UINT8 enemy_index, UINT8 award_points)
{
    if (enemies[enemy_index].state != ENEMY_ALIVE) return;
    enemies[enemy_index].state = ENEMY_EXPLODING;
    enemies[enemy_index].explosion_timer = 14;
    set_sprite_tile((UINT8)(ENEMY_FIRST + enemy_index), TILE_EXPLOSION_A);
    sound_explosion();
    if (award_points)
    {
        score = (UINT16)(score + 10U);
        wave_kills++;
    }
}

static void use_smart_bomb(void)
{
    UINT8 i;
    if (smart_bombs == 0) return;
    smart_bombs--;
    for (i = 0; i < ENEMY_COUNT; i++)
    {
        if (enemies[i].state == ENEMY_ALIVE)
        {
            score = (UINT16)(score + 20U);
            wave_kills++;
            enemies[i].state = ENEMY_EXPLODING;
            enemies[i].explosion_timer = 18;
            set_sprite_tile((UINT8)(ENEMY_FIRST + i), TILE_EXPLOSION_B);
        }
    }
    for (i = 0; i < FOE_BULLET_COUNT; i++)
    {
        enemy_bullets[i].active = 0;
        hide_sprite((UINT8)(FOE_BULLET_FIRST + i));
    }
    gotoxy(7, 8);
    printf("BOMB!");
    banner_timer = 24;
    sound_explosion();
}

static void update_player(UINT8 keys)
{
    if (keys & J_LEFT)
    {
        if (player_x > PLAYER_MIN_X) player_x = (UINT8)(player_x - 2U);
    }
    if (keys & J_RIGHT)
    {
        if (player_x < PLAYER_MAX_X) player_x = (UINT8)(player_x + 2U);
    }
    if (keys & J_UP)
    {
        if (player_y > PLAYER_MIN_Y) player_y = (UINT8)(player_y - 2U);
    }
    if (keys & J_DOWN)
    {
        if (player_y < PLAYER_MAX_Y) player_y = (UINT8)(player_y + 2U);
    }

    move_sprite(PLAYER_SPRITE, (UINT8)(player_x + 8), (UINT8)(player_y + 16));

    if (fire_cooldown != 0) fire_cooldown--;
    if ((keys & J_A) && fire_cooldown == 0)
    {
        fire_player_weapon();
        fire_cooldown = 9;
    }

    if (player_invulnerable != 0)
    {
        player_invulnerable--;
        if ((frame_number & 4U) != 0)
            set_sprite_tile(PLAYER_SPRITE, TILE_EMPTY);
        else
            set_sprite_tile(PLAYER_SPRITE, TILE_PLAYER);
    }
    else
    {
        set_sprite_tile(PLAYER_SPRITE, TILE_PLAYER);
    }
}

static void update_projectiles(void)
{
    UINT8 i;
    for (i = 0; i < BULLET_COUNT; i++)
    {
        if (player_bullets[i].active)
        {
            if (player_bullets[i].y < 5)
            {
                player_bullets[i].active = 0;
                hide_sprite((UINT8)(BULLET_FIRST + i));
            }
            else
            {
                player_bullets[i].y = (UINT8)(player_bullets[i].y - 4U);
                move_sprite((UINT8)(BULLET_FIRST + i),
                            (UINT8)(player_bullets[i].x + 8),
                            (UINT8)(player_bullets[i].y + 16));
            }
        }
    }

    for (i = 0; i < FOE_BULLET_COUNT; i++)
    {
        if (enemy_bullets[i].active)
        {
            enemy_bullets[i].y = (UINT8)(enemy_bullets[i].y + 2U);
            if (enemy_bullets[i].y > 145)
            {
                enemy_bullets[i].active = 0;
                hide_sprite((UINT8)(FOE_BULLET_FIRST + i));
            }
            else
            {
                move_sprite((UINT8)(FOE_BULLET_FIRST + i),
                            (UINT8)(enemy_bullets[i].x + 8),
                            (UINT8)(enemy_bullets[i].y + 16));
                if (player_invulnerable == 0
                        && rectangles_touch(enemy_bullets[i].x, enemy_bullets[i].y,
                                            player_x, player_y))
                {
                    enemy_bullets[i].active = 0;
                    hide_sprite((UINT8)(FOE_BULLET_FIRST + i));
                    damage_player();
                }
            }
        }
    }
}

static void update_enemies(void)
{
    UINT8 i;
    UINT8 b;
    UINT8 speed;

    speed = wave_number >= 5 ? 2 : 1;
    for (i = 0; i < ENEMY_COUNT; i++)
    {
        if (enemies[i].state == ENEMY_EXPLODING)
        {
            if (enemies[i].explosion_timer != 0)
            {
                enemies[i].explosion_timer--;
                if ((enemies[i].explosion_timer & 3U) == 0)
                    set_sprite_tile((UINT8)(ENEMY_FIRST + i), TILE_EXPLOSION_B);
                else
                    set_sprite_tile((UINT8)(ENEMY_FIRST + i), TILE_EXPLOSION_A);
            }
            else
            {
                enemies[i].state = ENEMY_OFF;
                hide_sprite((UINT8)(ENEMY_FIRST + i));
            }
        }
        else if (enemies[i].state == ENEMY_ALIVE)
        {
            enemies[i].y = (UINT8)(enemies[i].y + speed);
            move_sprite((UINT8)(ENEMY_FIRST + i),
                        (UINT8)(enemies[i].x + 8),
                        (UINT8)(enemies[i].y + 16));

            if (enemies[i].fire_timer != 0)
                enemies[i].fire_timer--;
            else
            {
                fire_enemy_weapon(i);
                if (wave_number < 7)
                    enemies[i].fire_timer = (UINT8)(65U - wave_number * 5U);
                else
                    enemies[i].fire_timer = 28;
            }

            for (b = 0; b < BULLET_COUNT; b++)
            {
                if (player_bullets[b].active
                        && rectangles_touch(player_bullets[b].x, player_bullets[b].y,
                                            enemies[i].x, enemies[i].y))
                {
                    player_bullets[b].active = 0;
                    hide_sprite((UINT8)(BULLET_FIRST + b));
                    explode_enemy(i, 1);
                    break;
                }
            }

            if (enemies[i].state == ENEMY_ALIVE && player_invulnerable == 0
                    && rectangles_touch(player_x, player_y, enemies[i].x, enemies[i].y))
            {
                explode_enemy(i, 0);
                damage_player();
            }

            if (enemies[i].state == ENEMY_ALIVE && enemies[i].y > 137)
            {
                enemies[i].state = ENEMY_OFF;
                hide_sprite((UINT8)(ENEMY_FIRST + i));
                damage_player();
            }
        }
    }
}

static void update_wave(void)
{
    UINT8 target;
    target = (UINT8)(4U + wave_number * 2U);
    if (wave_kills >= target)
    {
        wave_kills = 0;
        if (wave_number < 99) wave_number++;
        spawn_timer = 18;
        gotoxy(7, 8);
        printf("WAVE %u", (unsigned int)wave_number);
        banner_timer = 28;
    }
}

static void update_game(UINT8 keys)
{
    if ((keys & J_START) && !(previous_keys & J_START))
    {
        game_state = GAME_PAUSED;
        gotoxy(7, 8);
        printf("PAUSED");
        gotoxy(2, 10);
        printf("START TO RESUME");
        return;
    }

    if ((keys & J_B) && !(previous_keys & J_B))
        use_smart_bomb();

    update_player(keys);
    update_projectiles();
    update_enemies();

    if (game_state == GAME_OVER) return;

    if (spawn_timer != 0) spawn_timer--;
    else
    {
        spawn_enemy();
        if (wave_number < 6)
            spawn_timer = (UINT8)(46U - wave_number * 4U);
        else
            spawn_timer = 18;
    }

    update_wave();

    if (banner_timer != 0) banner_timer--;
    else
    {
        gotoxy(0, 8);
        printf("                    ");
    }

    if (hud_timer != 0) hud_timer--;
    else
    {
        show_hud();
        hud_timer = 10;
    }

    frame_number++;
}

static void resume_game(void)
{
    clear_text_rows(2, 18);
    game_state = GAME_PLAYING;
    show_hud();
}

void main(void)
{
    UINT8 keys;

    DISPLAY_OFF;
    SPRITES_8x8;
    set_sprite_data(0, 7, (unsigned char *)aircraft_tiles);
    hide_all_sprites();
    sound_init();
    DISPLAY_ON;
    SHOW_BKG;
    SHOW_SPRITES;

    show_title();

    while (1)
    {
        keys = joypad();

        if (game_state == GAME_TITLE)
        {
            if ((keys & J_START) && !(previous_keys & J_START))
                start_game();
        }
        else if (game_state == GAME_PLAYING)
        {
            update_game(keys);
        }
        else if (game_state == GAME_PAUSED)
        {
            if ((keys & J_START) && !(previous_keys & J_START))
                resume_game();
        }
        else if (game_state == GAME_OVER)
        {
            if ((keys & J_START) && !(previous_keys & J_START))
            {
                show_title();
                game_state = GAME_TITLE;
            }
        }

        previous_keys = keys;
        wait_vbl_done();
    }
}
