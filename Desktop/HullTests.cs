public partial class FactoryGame
{
    internal static void CheckHull(){
        foreach(var h in new[]{new Hull(),new Hull(36,20,12,20,20,8,8),new Hull(60,30,30,0,0,0,0,5)}){
            for(int step=0;step<5;step++){
                var d=h.Build(step);
                if(d.Parts.Count!=(step==0?1:step+2))throw new Exception("Hull step");
                foreach(var p in d.Parts){
                    int cells=0;
                    PixelModel.Bake(p,false,false,0,(_,_,_,_,_)=>cells++);
                    if(cells==0)throw new Exception("Empty "+p.Name);
                }
                foreach(var issue in Balance.Check(d))
                    if(issue.Id!=0)throw new Exception(issue.Id+" "+issue.Text);
            }
            var plan=h.Build(4);
            var shop=new Workshop();shop.Add(new());
            if(!shop.Commit(new Factory(),plan))throw new Exception("Hull commit");
            var json=System.Text.Json.JsonSerializer.Serialize(shop,SaveJson.Default.Workshop);
            var saved=System.Text.Json.JsonSerializer.Deserialize(json,SaveJson.Default.Workshop).Current;
            if(saved.Parts[1].Profile.Count!=4||saved.Parts[3].FrontInset!=h.Nose||saved.Parts[5].Mounts.Count!=3)
                throw new Exception("Hull save");
        }
    }
}
