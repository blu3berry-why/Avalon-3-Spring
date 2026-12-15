package blu3berry.why.avalon.tests.db.lobby

import blu3berry.why.avalon.mockdata.builders.LobbyBuilder
import blu3berry.why.avalon.model.db.UserRoleMap
import blu3berry.why.avalon.model.db.lobby.extensions.sees
import blu3berry.why.avalon.model.enums.ROLE
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LobbySeesTest {

    @Test
    fun `sees should return all evil users except Mordred for Merlin role`() {
        // Arrange
        val lobby = LobbyBuilder("lobby_sees_test")
            .apply {

                this.userRoles
                    .addAll(
                        mutableListOf(
                            UserRoleMap("Player_Merlin", ROLE.MERLIN),
                            UserRoleMap("Player_Mordred", ROLE.MORDRED),
                            UserRoleMap("Player_Assassin", ROLE.ASSASSIN),
                            UserRoleMap("Player_Morgana", ROLE.MORGANA),
                            UserRoleMap("Player_Oberon", ROLE.OBERON),
                            UserRoleMap("Player_Minion_of_Mordred", ROLE.MINION_OF_MORDRED),
                            UserRoleMap("Player_Servant_of_Arthur", ROLE.SERVANT_OF_ARTHUR),
                            UserRoleMap("Player_Percival", ROLE.PERCIVAL),
                            UserRoleMap("Player_Arnold", ROLE.ARNOLD),

                            )
                    )
            }
            .build()

        // Act
        val result = lobby.sees(ROLE.MERLIN, "Player1")

        // Assert
        assertEquals(listOf("Player_Assassin", "Player_Morgana", "Player_Oberon", "Player_Minion_of_Mordred"), result)
    }

    @Test
    fun `sees should return all users looking like Merlin for Percival role`() {
        // Arrange
        val lobby = LobbyBuilder("lobby_sees_test")
            .apply {


                userRoles.addAll(
                    mutableListOf(
                        UserRoleMap("Player_Merlin", ROLE.MERLIN),
                        UserRoleMap("Player_Mordred", ROLE.MORDRED),
                        UserRoleMap("Player_Assassin", ROLE.ASSASSIN),
                        UserRoleMap("Player_Morgana", ROLE.MORGANA),
                        UserRoleMap("Player_Oberon", ROLE.OBERON),
                        UserRoleMap("Player_Minion_of_Mordred", ROLE.MINION_OF_MORDRED),
                        UserRoleMap("Player_Servant_of_Arthur", ROLE.SERVANT_OF_ARTHUR),
                        UserRoleMap("Player_Percival", ROLE.PERCIVAL),
                        UserRoleMap("Player_Arnold", ROLE.ARNOLD),
                    )
                )

            }
            .build()

        // Act
        val result = lobby.sees(ROLE.PERCIVAL, "Player_Percival")

        // Assert
        assertTrue(result.contains("Player_Morgana"))
        assertTrue(result.contains("Player_Merlin"))
    }

    @Test
    fun `sees should return an empty list for Servant of Arthur role`() {
        // Arrange
        val lobby = LobbyBuilder("lobby_sees_test")
            .apply {
                userRoles.addAll(
                    mutableListOf(
                        UserRoleMap("Player_Merlin", ROLE.MERLIN),
                        UserRoleMap("Player_Mordred", ROLE.MORDRED),
                        UserRoleMap("Player_Assassin", ROLE.ASSASSIN),
                        UserRoleMap("Player_Morgana", ROLE.MORGANA),
                        UserRoleMap("Player_Oberon", ROLE.OBERON),
                        UserRoleMap("Player_Minion_of_Mordred", ROLE.MINION_OF_MORDRED),
                        UserRoleMap("Player_Servant_of_Arthur", ROLE.SERVANT_OF_ARTHUR),
                        UserRoleMap("Player_Percival", ROLE.PERCIVAL),
                        UserRoleMap("Player_Arnold", ROLE.ARNOLD)
                    )
                )
            }
            .build()

        // Act
        val result = lobby.sees(ROLE.SERVANT_OF_ARTHUR, "Player_Servant_of_Arthur")

        // Assert
        assertTrue(result.isEmpty())
    }


    private fun fullTable(vararg seats: UserRoleMap) = LobbyBuilder("lobby_sees_test")
        .apply { userRoles.addAll(seats) }
        .build()

    private val everyRole = arrayOf(
        UserRoleMap("Player_Merlin", ROLE.MERLIN),
        UserRoleMap("Player_Mordred", ROLE.MORDRED),
        UserRoleMap("Player_Assassin", ROLE.ASSASSIN),
        UserRoleMap("Player_Morgana", ROLE.MORGANA),
        UserRoleMap("Player_Oberon", ROLE.OBERON),
        UserRoleMap("Player_Minion_of_Mordred", ROLE.MINION_OF_MORDRED),
        UserRoleMap("Player_Servant_of_Arthur", ROLE.SERVANT_OF_ARTHUR),
        UserRoleMap("Player_Percival", ROLE.PERCIVAL),
        UserRoleMap("Player_Arnold", ROLE.ARNOLD),
    )

    @Test
    fun `Mordred is hidden from Merlin`() {
        val result = fullTable(*everyRole).sees(ROLE.MERLIN, "Player_Merlin")

        assertFalse(result.contains("Player_Mordred"))
    }

    @Test
    fun `Percival sees exactly Merlin and Morgana, in seat order so the order reveals nothing`() {
        val merlinFirst = fullTable(UserRoleMap("seat1", ROLE.MERLIN), UserRoleMap("seat2", ROLE.MORGANA), UserRoleMap("seat3", ROLE.PERCIVAL))
        val morganaFirst = fullTable(UserRoleMap("seat1", ROLE.MORGANA), UserRoleMap("seat2", ROLE.MERLIN), UserRoleMap("seat3", ROLE.PERCIVAL))

        assertEquals(listOf("seat1", "seat2"), merlinFirst.sees(ROLE.PERCIVAL, "seat3"))
        assertEquals(listOf("seat1", "seat2"), morganaFirst.sees(ROLE.PERCIVAL, "seat3"))
    }

    @Test
    fun `the other evil players do not see Oberon`() {
        val result = fullTable(*everyRole).sees(ROLE.ASSASSIN, "Player_Assassin")

        assertEquals(listOf("Player_Mordred", "Player_Morgana", "Player_Minion_of_Mordred"), result)
    }

    @Test
    fun `Oberon sees no one`() {
        val result = fullTable(*everyRole).sees(ROLE.OBERON, "Player_Oberon")

        assertTrue(result.isEmpty())
    }

    @Test
    fun `Arnold sees no one`() {
        val result = fullTable(*everyRole).sees(ROLE.ARNOLD, "Player_Arnold")

        assertTrue(result.isEmpty())
    }

}
