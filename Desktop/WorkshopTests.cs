using Microsoft.Xna.Framework;
static class WorkshopTests
{
    static void Check(bool ok,string msg){if(!ok)throw new Exception(msg);}
    public static void Run(){
        foreach(var kind in Enum.GetValues<Kind>())
        foreach(var piece in Kit.For(new Part{K=kind,Classic=0}))
            Check(piece.Description.Length is >0 and <=81,$"Description {kind} / {piece.Name}");
        string file=Path.GetTempFileName();
        try{
            for(int version=2;version<=3;version++){
                using(var writer=new BinaryWriter(File.Create(file))){
                    writer.Write(16);writer.Write(5);writer.Write(2);writer.Write(32);
                    writer.Write(new byte[Factory.N*4]);
                    if(version==3){writer.Write(3);writer.Write(11);}
                }
                var legacy=Factory.Load(file);
                Check(legacy.Plates==16&&legacy.Steps==32&&legacy.Engines==2,"legacy stock");
                if(version==3)Check(legacy.Shop.Current.Paid.Count==22&&legacy.Tanks==11,"milestones");
            }
            var fresh=new Factory{Plates=100,Gears=2,Engines=1};
            var project=new Plan();
            fresh.Shop.Add(project);
            var hull=project.Add(Kind.Днище,0,0,6,104,54,18);
            var engine=project.Add(Kind.Мотор,0,0,7,12,10,6,hull.Id,1);
            project.Add(Kind.Ствол,64,0,15,44,2,6,hull.Id,1);
            project.Row(-1,7);project.Row(1,7);
            Check(!Balance.Check(project).Any(i=>i.Critical),"scratch");
            Check(!fresh.Shop.Install(fresh,engine)&&fresh.Shop.Install(fresh,hull)&&fresh.Shop.Install(fresh,engine),"mounts");
            var mount=project.Parts[3];
            Check(fresh.Shop.Install(fresh,mount),"independent");
            var change=project.Copy();change.Find(hull.Id).Armor=2;
            Check(fresh.Shop.RemoveSet(change).SetEquals([hull.Id,engine.Id]),"dependents");
            Check(!fresh.Shop.Commit(fresh,change)&&fresh.Engines==0,"confirm");
            Check(fresh.Shop.Commit(fresh,change,true)&&fresh.Plates==99&&fresh.Engines==1&&change.Paid.ContainsKey(mount.Id),"paid");
            Check(fresh.Shop.Commit(fresh,change.Copy(),true,0,hull.Id)&&fresh.Plates==99,"once");
            foreach(var p in fresh.Shop.Current.Parts.Where(p=>p.Id!=mount.Id))
                Check(fresh.Shop.Install(fresh,p),"install "+p.Id);
            Check(fresh.Shop.Release(fresh),"scratch release");
            for(int n=0;n<5;n++){
                var d=Plan.Sample(n);
                var errors=Balance.Check(d).Where(i=>i.Critical).ToArray();
                Check(errors.Length==0,n+" "+string.Join(" ",errors.Select(i=>i.ToString())));
                var f=new Factory{Plates=10000,Gears=100,Engines=100};
                var w=f.Shop;w.Add(d);
                for(int j=0;j<2;j++){
                    foreach(var p in d.Parts)Check(w.Install(f,p)&&!w.Install(f,p),p.Name);
                    Check(w.Release(f)&&!w.Release(f)&&f.Tanks==j+1,"release");
                }
            }
            var manual=new Factory{Plates=34,Gears=5,Engines=2};
            manual.Shop.Add(Plan.Sample(0));
            int actions=0;
            for(int i=0;i<30;i++){
                var d=manual.Shop.Current;var p=d.Parts[i];
                int steps=Kit.For(p).Length;
                actions+=steps;
                d.Work[p.Id]=steps-1;
                Check(!manual.Shop.Fasten(manual,p),"partial");
                manual.Save(file);manual=Factory.Load(file);
                d=manual.Shop.Current;p=d.Parts[i];
                Check(d.Work[p.Id]==steps-1,"resume");
                d.Work[p.Id]++;
                Check(manual.Shop.Fasten(manual,p)&&!d.Work.ContainsKey(p.Id),"manual");
            }
            Check(manual.Shop.Release(manual)&&manual.Plates+manual.Gears+manual.Engines==0,"manual release");
            Console.WriteLine("Classic actions "+actions);
            var classic=Plan.Sample(0);
            Check(Balance.Total(classic.Parts)==new Price(34,5,2),"classic");
            for(int i=0;i<=30;i++){
                using(var b=new BinaryWriter(File.Create(file))){
                    b.Write(34);b.Write(5);b.Write(2);b.Write(81);b.Write(new byte[200]);
                    b.Write(i);b.Write(7);b.Write(4);
                }
                var f=Factory.Load(file);
                Check(f.Tanks==7&&f.Plates==34&&f.Shop.Current.Paid.Count==i%30,"migration");
                f.Save(file);f=Factory.Load(file);
                Check(f.Shop.Current.Paid.Count==i%30&&f.Shop.Current.Parts.Count==30,"reload");
                if(i<30)Check(f.Shop.Install(f,f.Shop.Current.Parts[i]),"stage "+i);
            }
            var factory=new Factory{Plates=0};var shop=factory.Shop;
            var plan=Plan.Sample(1);shop.Add(plan);
            var copy=plan.Copy();var gun=copy.Parts.Last();gun.Bore=122;
            Check(plan.Parts.Last().Bore==76&&Balance.Mass(gun)>Balance.Mass(plan.Parts.Last()),"bore");
            var motor=copy.Parts.First(p=>p.Inside);
            var twin=copy.Duplicate(motor,true);
            Check(Balance.Check(copy).Any(i=>i.Text.StartsWith("ПЕРЕС")),"collision");
            twin.Y=12;twin.Mirror();Check(twin.Y==-12&&motor.Y==0,"mirror");
            Check(!shop.Install(factory,plan.Parts[0]),"short");
            factory.Plates=100;
            Check(shop.Install(factory,plan.Parts[0]),"fit");
            copy=plan.Copy();copy.Parts[0].Armor++;
            Check(!shop.Commit(factory,copy)&&shop.Commit(factory,copy,true)&&factory.Plates==100,"refund");
            Check(shop.Commit(factory,shop.History(-1),false,-1)&&shop.Current.Parts[0].Armor==1&&factory.Plates==100,"undo");
            Check(shop.Commit(factory,shop.History(1),false,1)&&shop.Current.Parts[0].Armor==2,"redo");
            copy=shop.Current.Copy();copy.Parts[0].Points=[new(0,0),new(5,5),new(0,5),new(5,0)];
            Check(!shop.Commit(factory,copy),"cross");
        }finally{File.Delete(file);}
    }
}

