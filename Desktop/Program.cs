if(args.Contains("--test"))
{
    void Check(bool ok,string name){if(!ok) throw new Exception(name);}
    var f=new Factory();
    for(int d=0;d<4;d++)
    foreach(int side in new[]{1,-1})
    {
        var line=new Factory();
        line.Build(22,2,d);
        int input=line.Next(22,4+side);
        line.Build(input,2,(d+2+side)%4);
        Check(line.BeltCurve(22)==side,"corner");
        var start=FactoryGame.BeltPosition(d,side,0);
        var end=FactoryGame.BeltPosition(d,side,1);
        Microsoft.Xna.Framework.Vector2 Offset(int j)=>new((j%10-2)*100,(j/10-2)*100);
        Check((start-Offset(input)-FactoryGame.BeltPosition(line.Dir[input],0,1)).Length()<.001f,"entry");
        Check((end-Offset(line.Next(22))-FactoryGame.BeltPosition(d,0,0)).Length()<.001f,"exit");
        line.Build(input,0,0);
        Check(line.BeltCurve(22)==0,"remove corner");
    }
    Check(f.Kind.All(x=>x==0) && !f.Build(0,1,0),"start");
    Check(f.Build(12,1,0)&&f.Build(13,2,0)&&f.Build(14,3,0),"line");
    for(int i=0;i<80;i++) f.Tick();
    Check(f.Plates==44,"production");
    f.Build(13,0,0);
    Check(f.Build(13,4,0)&&f.Build(0,6,0)&&f.Build(1,7,0),"assembly");
    for(int i=0;i<180;i++) f.Tick();
    Check(f.Engines>=3,"motors");
    Check(f.Build(31,8,0)&&f.Build(32,5,0)&&f.Build(33,9,0)&&f.Build(42,3,0),"advanced");
    f.Tick();f.Tick();Check(f.Cargo[33]==2,"straight");
    f.Tick();f.Tick();Check(f.Cargo[42]==2,"branch");
    int before=f.Engines;
    Check(f.Build(33,0,0)&&f.Engines==before+2,"refund");
    var plant=new Factory{Plates=500,Gears=3,Engines=4};
    Check(plant.Explore()&&!plant.Build(50,2,0)&&plant.Next(9)<0,"survey");
    Check(plant.Explore()&&plant.Next(9)==50&&plant.Deposit.Contains((byte)2),"land");
    plant.Deposit[18]=1;plant.Deposit[9]=2;
    Check(plant.Build(18,1,0)&&plant.Build(9,1,1)&&plant.Build(19,10,0)
        &&plant.Build(60,2,0)&&plant.Build(61,12,0),"alloy line");
    for(int i=0;i<20;i++)plant.Tick();
    Check(plant.Alloy>=5&&plant.Explore()&&plant.Explore()&&plant.Deposit.Contains((byte)3),"frontier");
    plant.Deposit[51]=3;
    Check(plant.Build(61,0,0)&&plant.Build(61,11,0)&&plant.Build(51,1,1)
        &&plant.Build(62,12,0),"precision line");
    for(int i=0;i<12;i++)plant.Tick();
    var path=Path.GetTempFileName();
    try{
        plant.Save(path);
        var copy=Factory.Load(path);
        Check(copy.Open==3&&copy.Deposit.SequenceEqual(plant.Deposit)&&copy.A.SequenceEqual(plant.A)
            &&copy.B.SequenceEqual(plant.B)&&copy.Material.SequenceEqual(plant.Material)
            &&copy.Precision==plant.Precision&&copy.Precision>0,"industrial save");
        int motors=copy.Engines;
        Check(copy.Build(0,7,0),"assembler");
        for(int i=0;i<6;i++)copy.Tick();
        Check(copy.Engines==motors+2,"precision motors");
    }finally{File.Delete(path);}
    Check(Factory.Recipes.Length==20,"station count");
    for(int k=13;k<=32;k++){
        var r=Factory.Process[k];
        var line=new Factory{Plates=100,Engines=2};
        Check(line.Build(22,k,0)&&line.Build(21,2,0)&&line.Build(12,2,1)&&line.Build(23,2,0),r.Name);
        line.Cargo[21]=1;line.Material[21]=r.Left;
        line.Tick();
        if(r.Right!=0){
            line.Tick();
            Check(line.A[22]==1&&line.Cargo[23]==0,"wait "+r.Name);
            line.Cargo[12]=1;line.Material[12]=r.Right;
            line.Tick();
        }
        line.Tick();
        Check(line.Cargo[23]==1&&line.Material[23]==r.Output&&line.A[22]+line.B[22]==0,"output "+r.Name);
        Check(Factory.Stored(r.Output)||Factory.Process.Any(t=>t!=null&&(t.Left==r.Output||t.Right==r.Output)),"route "+r.Name);
        Check(line.Build(22,0,0)&&line.Plates==97&&line.Engines==2,"refund "+r.Name);
    }
    WorkshopTests.Run();
    FactoryGame.CheckTemplates();
    FactoryGame.CheckHull();
    Console.WriteLine("OK");
    return;
}
using var game = new FactoryGame();
if(args.Contains("--belts"))game.BeltDemo=true;
if(args.Contains("--host-test")||args.Contains("--guest-test")){game.LinkTest(args.Contains("--host-test"));return;}
if(args.Contains("--ui-test"))game.Smoke();game.Run();

