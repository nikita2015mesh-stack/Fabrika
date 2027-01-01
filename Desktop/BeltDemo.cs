public partial class FactoryGame
{
    public bool BeltDemo;
    void StartBeltDemo()
    {
        world=new Factory{Transient=true,Plates=100};
        menu=false;
        tool=2;
        world.Build(12,1,0);
        foreach(var (cell,direction) in new[]{(13,0),(14,1),(24,1),(34,0),(35,0),(36,3),(26,3),(16,0),(17,0)})
            world.Build(cell,2,direction);
        world.Build(18,3,0);
    }
}

