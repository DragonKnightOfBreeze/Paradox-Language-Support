package icu.windea.pls.lang.inspections.csv.expression

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see IncorrectColumnNameInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectColumnNameInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris) // on demand
        myFixture.enableInspections(IncorrectColumnNameInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region rowTypeIsKey

    @Test
    fun rowTypeIsKey_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/key/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status;flag
            k1;0;yes;red_flag
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsKey_missing_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/key/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status
            k1;0;yes
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsKey_unsorted_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/key/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;flag;status
            k1;0;red_flag;yes
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsKey_unknown_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/key/test.csv")
        myFixture.configureByText("test.csv") {
            val m1 = "Unexpected column name (row config: test_row_key, expect one of: flag)"
            """
            id;number;status;${error(m1)}unknown${errorEnd()}
            k1;0;yes;unknown
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsKey_extraUnknown_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/key/test.csv")
        myFixture.configureByText("test.csv") {
            val m1 = "Unexpected column name (row config: test_row_key, column index out of bound)"
            """
            id;number;status;flag;${error(m1)}unknown${errorEnd()}
            k1;0;yes;red_flag;unknown
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsKey_mismatchedHeaderSize_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/key/test.csv")
        myFixture.configureByText("test.csv") {
            val m1 = "Unexpected column name (row config: test_row_key, column index out of bound)"
            """
            id;number;status;flag;${error(m1)}plus${errorEnd()}
            k1;0;yes;red_flag
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsKey_mismatchedRowSize_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/key/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status;flag
            k1;0;yes;red_flag;plus;plus
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsKey_skipLastColumn_correct_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/key_skip_last_column/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status;flag
            k1;0;yes;red_flag
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsKey_skipLastColumn_ignoreHeaderColumn_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/key_skip_last_column/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status;flag;end_column
            k1;0;yes;red_flag;
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsKey_skipLastColumn_ignoreRowColumn_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/key_skip_last_column/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status;flag;end_column
            k1;0;yes;red_flag;123
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    // endregion

    // region rowTypeIsIndex

    @Test
    fun rowTypeIsIndex_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/index/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status;flag;status
            k1;0;yes;red_flag;no
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsIndex_missing_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/index/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status
            k1;0;yes
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsIndex_unsorted_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/index/test.csv")
        myFixture.configureByText("test.csv") {
            val m1 = "Unexpected column name (row config: test_row_index, expect: status)"
            val m2 = "Unexpected column name (row config: test_row_index, expect: flag)"
            """
            id;number;${error(m1)}flag${errorEnd()};${error(m2)}status${errorEnd()};status
            k1;0;red_flag;yes;no
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsIndex_unknown_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/index/test.csv")
        myFixture.configureByText("test.csv") {
            val m1 = "Unexpected column name (row config: test_row_index, expect: status)"
            """
             id;number;status;flag;${error(m1)}unknown${errorEnd()}
            k1;0;yes;red_flag;unknown
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsIndex_extraUnknown_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/index/test.csv")
        myFixture.configureByText("test.csv") {
            val m1 = "Unexpected column name (row config: test_row_index, column index out of bound)"
            """
            id;number;status;flag;status;${error(m1)}unknown${errorEnd()}
            k1;0;yes;red_flag;no;unknown
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsIndex_mismatchedHeaderSize_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/index/test.csv")
        myFixture.configureByText("test.csv") {
            val m1 = "Unexpected column name (row config: test_row_index, column index out of bound)"
            """
            id;number;status;flag;status;${error(m1)}addon${errorEnd()}
            k1;0;yes;red_flag;no
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsIndex_mismatchedColumnSize_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/index/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status;flag;status
            k1;0;yes;red_flag;no;addon;another
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsIndex_skipLastColumn_correct_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/index_skip_last_column/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status;flag;status
            k1;0;yes;red_flag;no
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsIndex_skipLastColumn_ignoreHeaderColumn_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/index_skip_last_column/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status;flag;status;end_column
            k1;0;yes;red_flag;no
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun rowTypeIsIndex_skipLastColumn_ignoreRowColumn_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_rows/index_skip_last_column/test.csv")
        myFixture.configureByText("test.csv") {
            """
            id;number;status;flag;status;end_column
            k1;0;yes;red_flag;no;123
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    // endregion

    // region ignored

    @Test
    fun noSemantic_ignored() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.csv")
        myFixture.configureByText("test.csv", """
            id;number;status;flag
            k1;0;yes;red_flag
        """.trimIndent())
        myFixture.checkHighlighting()
    }

    // endregion
}
