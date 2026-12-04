package modcore;

import modcore.radar.FurnitureCatalog;
import modcore.radar.FurnitureCatalog.Part;
import modcore.radar.FurnitureCatalog.Tile;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class FurnitureCatalogTest {
    @Test void onlyReciprocalFacingsForTheSamePartShareAStableTarget() {
        var catalogue=new FurnitureCatalog();
        catalogue.add(tile("office_2","Type A Blue","Cubicle",List.of("office_1","office_3")));
        catalogue.add(tile("office_1","Type A Blue","Cubicle",List.of("office_2","office_4","office_5")));
        catalogue.add(tile("office_3","Type A Blue","Cubicle",List.of()));
        catalogue.add(tile("office_4","Type A Blue","Cubicle Corner",List.of("office_1")));
        catalogue.add(tile("office_5","Type A Grey","Cubicle",List.of("office_1")));
        catalogue.finishInput();while(!catalogue.advance()){}
        assertEquals("office_1",catalogue.match("office_2").id());
        assertEquals(Set.of("office_1","office_3","office_4","office_5"),catalogue.entries().stream().map(FurnitureCatalog.Entry::id).collect(Collectors.toSet()));
        assertEquals(List.of("office_1","office_2"),catalogue.entries().stream().filter(e->e.id().equals("office_1")).findFirst().orElseThrow().sprites());
    }

    @Test void explicitGridMembershipSharesTheTargetWithoutMergingAdjacentDefinitions() {
        var catalogue=new FurnitureCatalog();
        var left=new Part("bed_0",0,0,0);var right=new Part("bed_1",1,0,0);var parts=List.of(left,right);
        catalogue.add(new Tile("bed_1","","Bed","Bed",List.of(),right,parts));
        catalogue.add(new Tile("bed_0","","Bed","Bed",List.of(),left,parts));
        catalogue.add(tile("bed_2","","Bed",List.of()));
        catalogue.finishInput();while(!catalogue.advance()){}
        assertEquals("bed_0",catalogue.match("bed_1").id());
        assertEquals(right,catalogue.match("bed_1").member());
        assertEquals(parts,catalogue.match("bed_1").parts());
        assertEquals("bed_2",catalogue.match("bed_2").id());
    }

    private static Tile tile(String id,String group,String name,List<String> facing) {
        return new Tile(id,group,name,name,facing,null,List.of());
    }
}
