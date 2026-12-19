package cn.captainleo.pad;

import static org.junit.Assert.assertEquals;

import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;

public class GridTest {
  @Test
  public void chooseLayoutForAvailableSpace() {
    assertEquals(Grid.COMPACT, Grid.select(180, 110));
    assertEquals(Grid.LARGE, Grid.select(110, 190));
    assertEquals(Grid.LARGE, Grid.select(210, 244));
    assertEquals(Grid.LARGE, Grid.select(150, 150));
    assertEquals(Grid.COMPACT, Grid.select(151, 150));
    assertEquals(Grid.COMPACT, Grid.select(0, 150));
    assertEquals(Grid.COMPACT, Grid.select(300, 240));
    assertEquals(Grid.COMPACT, Grid.select(300, 160));
    assertEquals(Grid.LARGE, Grid.select(280, 320));
  }

  @Test
  public void actionKeysChangeOrderOnlyInLandscape() {
    int[] rightColumn = {11, 9, 10};
    for (int i = 0; i < 3; i++) {
      assertEquals(3, Grid.COMPACT.column(rightColumn[i]));
      assertEquals(i, Grid.COMPACT.row(rightColumn[i]));
      assertEquals(i, Grid.LARGE.column(9 + i));
      assertEquals(3, Grid.LARGE.row(9 + i));
    }
  }

  @Test
  public void touchCoordinatesMatchBothLauncherLayouts() throws Exception {
    verify(Grid.COMPACT, "pad_compact.xml");
    verify(Grid.LARGE, "pad.xml");
  }

  private void verify(Grid grid, String name) throws Exception {
    Element layout =
        DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(new File("src/main/res/layout", name))
            .getDocumentElement();
    org.w3c.dom.NodeList images = layout.getElementsByTagName("ImageView");
    int found = 0;
    for (int i = 0; i < images.getLength(); i++) {
      Element image = (Element) images.item(i);
      String id = image.getAttribute("android:id");
      if (!id.startsWith("@+id/k")) continue;
      int key = Integer.parseInt(id.substring(6));
      assertEquals(id, found % grid.columns, grid.column(key));
      assertEquals(id, found / grid.columns, grid.row(key));
      assertEquals(
          grid.columns,
          ((Element) image.getParentNode()).getElementsByTagName("ImageView").getLength());
      found++;
    }
    assertEquals(12, found);
    assertEquals(grid.keyRows, found / grid.columns);
  }
}
