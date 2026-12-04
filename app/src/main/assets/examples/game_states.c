#include <gb/gb.h>
#include <stdio.h>

enum GameState { TITLE, PLAYING, GAME_OVER };
enum GameState state = TITLE;

void main(void)
{
    DISPLAY_ON;
    SHOW_BKG;
    while (1)
    {
        switch (state)
        {
            case TITLE:
                printf("Press START");
                if (joypad() & J_START) state = PLAYING;
                break;
            case PLAYING:
                printf("Playing");
                if (joypad() & J_B) state = GAME_OVER;
                break;
            case GAME_OVER:
                printf("Game Over");
                if (joypad() & J_START) state = TITLE;
                break;
        }
        wait_vbl_done();
    }
}
